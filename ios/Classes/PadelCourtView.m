/**
 * ti.padelCourt
 *
 * iOS counterpart of android/src/ti/padelCourt/PadelCourtView.java.
 * A CADisplayLink drives the pulse and path animations, drawRect: renders
 * everything in court meters through a single CGAffineTransform.
 */

#import "PadelCourtView.h"

// --- court geometry in meters ------------------------------------------------
static const CGFloat kCourtW = 10.0f;
static const CGFloat kCourtL = 20.0f;
static const CGFloat kServiceDepth = 3.0f; // service line -> back glass
static const CGFloat kNetY = kCourtL / 2.0f;

// --- animation timing --------------------------------------------------------
static const CFTimeInterval kPulseDuration = 1.4;
static const CFTimeInterval kPathDuration = 2.0;
static const CGFloat kPathOvershoot = 1.35f; // >1 => hold at the end
static const CGFloat kDefaultArrowSpeed = 7.5f; // ~default path length / kPathDuration

// the serve curve is a single quad bezier; we flatten it once into samples so
// we can trim it by arc length and read tangents (Android uses PathMeasure)
static const NSInteger kPathSamples = 96;

@implementation PadelCourtView {
  // --- colors ----------------------------------------------------------------
  UIColor *surfaceColor;
  UIColor *lineColor;
  UIColor *netColor;
  UIColor *coreColor;
  UIColor *pulseColor;
  UIColor *curveColor;
  UIColor *targetColor;

  // --- state -----------------------------------------------------------------
  CGPoint server;
  CGPoint target;
  CGFloat curvature;   // sideways bow of the serve line
  CGFloat arrowSpeed;  // court meters per second
  BOOL landscape;      // rotate the court 90° (length runs horizontally)
  BOOL arrowDashed;    // draw the serve curve as a dashed line

  CGFloat pulse;    // 0..1, restarts every cycle
  CGFloat progress; // 0..1, how much of the curve is drawn

  // --- flattened serve path --------------------------------------------------
  CGPoint pathPoints[kPathSamples + 1];
  CGFloat pathLengths[kPathSamples + 1]; // cumulative arc length
  CGFloat pathTotalLength;

  CADisplayLink *displayLink;
  CFTimeInterval pulseStart;
  CFTimeInterval pathStart;
}

- (instancetype)initWithFrame:(CGRect)frame
{
  if (self = [super initWithFrame:frame]) {
    [self commonInit];
  }
  return self;
}

- (instancetype)initWithCoder:(NSCoder *)coder
{
  if (self = [super initWithCoder:coder]) {
    [self commonInit];
  }
  return self;
}

- (void)commonInit
{
  self.opaque = NO;
  self.backgroundColor = [UIColor clearColor];
  self.contentMode = UIViewContentModeRedraw;

  surfaceColor = [UIColor colorWithRed:0x1B / 255.0 green:0x4B / 255.0 blue:0x73 / 255.0 alpha:1];
  lineColor = [UIColor colorWithRed:0xE8 / 255.0 green:0xEF / 255.0 blue:0xF5 / 255.0 alpha:1];
  netColor = [UIColor colorWithRed:0x0D / 255.0 green:0x2A / 255.0 blue:0x42 / 255.0 alpha:1];
  coreColor = [UIColor colorWithRed:0xFF / 255.0 green:0xD2 / 255.0 blue:0x4A / 255.0 alpha:1];
  pulseColor = coreColor;
  curveColor = coreColor;
  targetColor = [coreColor colorWithAlphaComponent:140.0 / 255.0];

  server = CGPointMake(2.5f, 18.5f);
  target = CGPointMake(7.5f, 4.5f);
  curvature = 0.22f;
  arrowSpeed = kDefaultArrowSpeed;
  landscape = NO;
  arrowDashed = NO;

  [self rebuildServePath];
}

#pragma mark - Public API

- (void)setServeWithServerX:(CGFloat)serverX serverY:(CGFloat)serverY targetX:(CGFloat)targetX targetY:(CGFloat)targetY
{
  server = CGPointMake(serverX, serverY);
  target = CGPointMake(targetX, targetY);
  [self rebuildServePath];
  [self restartPathAnimation];
}

- (void)setCurvature:(CGFloat)value
{
  curvature = value;
  [self rebuildServePath];
  [self setNeedsDisplay];
}

- (void)setArrowSpeed:(CGFloat)metersPerSecond
{
  if (metersPerSecond <= 0) {
    return;
  }
  arrowSpeed = metersPerSecond;
  [self restartPathAnimation];
}

- (void)setLandscape:(BOOL)value
{
  if (landscape == value) {
    return;
  }
  landscape = value;
  [self setNeedsDisplay];
}

- (void)setCourtColor:(UIColor *)color
{
  surfaceColor = color;
  [self setNeedsDisplay];
}

- (void)setCourtLineColor:(UIColor *)color
{
  lineColor = color;
  [self setNeedsDisplay];
}

- (void)setArrowColor:(UIColor *)color
{
  curveColor = color;
  [self setNeedsDisplay];
}

- (void)setArrowDashed:(BOOL)dashed
{
  if (arrowDashed == dashed) {
    return;
  }
  arrowDashed = dashed;
  [self setNeedsDisplay];
}

#pragma mark - Geometry

- (void)rebuildServePath
{
  CGFloat dx = target.x - server.x;
  CGFloat dy = target.y - server.y;
  CGFloat len = hypot(dx, dy);
  if (len < 0.0001f) {
    pathTotalLength = 0;
    return;
  }
  // control point = midpoint pushed along the perpendicular
  CGFloat midX = (server.x + target.x) / 2.0f;
  CGFloat midY = (server.y + target.y) / 2.0f;
  CGFloat perpX = -dy / len;
  CGFloat perpY = dx / len;
  CGFloat bow = len * curvature;
  CGPoint control = CGPointMake(midX + perpX * bow, midY + perpY * bow);

  pathPoints[0] = server;
  pathLengths[0] = 0;
  for (NSInteger i = 1; i <= kPathSamples; i++) {
    CGFloat t = (CGFloat)i / kPathSamples;
    CGFloat mt = 1.0f - t;
    CGPoint p = CGPointMake(mt * mt * server.x + 2.0f * mt * t * control.x + t * t * target.x,
                            mt * mt * server.y + 2.0f * mt * t * control.y + t * t * target.y);
    pathPoints[i] = p;
    pathLengths[i] = pathLengths[i - 1] + hypot(p.x - pathPoints[i - 1].x, p.y - pathPoints[i - 1].y);
  }
  pathTotalLength = pathLengths[kPathSamples];
}

/** Maps court meters into the (4% padded) view bounds, keeping the aspect ratio. */
- (CGAffineTransform)courtTransform
{
  CGRect bounds = self.bounds;
  CGFloat padding = 0.04f * MIN(bounds.size.width, bounds.size.height);
  CGRect viewport = CGRectInset(bounds, padding, padding);
  if (CGRectIsEmpty(viewport)) {
    return CGAffineTransformIdentity;
  }

  CGFloat courtW = landscape ? kCourtL : kCourtW;
  CGFloat courtH = landscape ? kCourtW : kCourtL;
  CGFloat scale = MIN(viewport.size.width / courtW, viewport.size.height / courtH);
  CGAffineTransform t = CGAffineTransformMake(scale, 0, 0, scale,
                                              CGRectGetMidX(viewport) - courtW * scale / 2.0f,
                                              CGRectGetMidY(viewport) - courtH * scale / 2.0f);
  if (landscape) {
    // map court coords (x,y) -> (20-y, x) so the near baseline (y=20) lands
    // on the left edge
    t = CGAffineTransformTranslate(t, kCourtL, 0);
    t = CGAffineTransformRotate(t, (CGFloat)M_PI_2);
  }
  return t;
}

#pragma mark - Drawing

- (void)drawRect:(CGRect)rect
{
  CGContextRef ctx = UIGraphicsGetCurrentContext();
  if (ctx == NULL) {
    return;
  }
  CGContextSaveGState(ctx);
  CGContextConcatCTM(ctx, [self courtTransform]); // from here on: 1 unit == 1 meter

  [self drawCourt:ctx];
  [self drawTargetRing:ctx];
  [self drawServeCurve:ctx];
  [self drawServerDot:ctx];

  CGContextRestoreGState(ctx);
}

- (void)drawCourt:(CGContextRef)ctx
{
  CGRect court = CGRectMake(0, 0, kCourtW, kCourtL);

  CGContextSetFillColorWithColor(ctx, surfaceColor.CGColor);
  CGContextFillRect(ctx, court);

  CGContextSetStrokeColorWithColor(ctx, lineColor.CGColor);
  CGContextSetLineWidth(ctx, 0.09f); // 9 cm, like real court lines
  CGContextStrokeRect(ctx, court);

  // service lines, 3 m in front of each back glass, and the centre line
  CGPoint lines[] = {
    { 0, kServiceDepth }, { kCourtW, kServiceDepth },
    { 0, kCourtL - kServiceDepth }, { kCourtW, kCourtL - kServiceDepth },
    { kCourtW / 2.0f, kServiceDepth }, { kCourtW / 2.0f, kCourtL - kServiceDepth }
  };
  CGContextStrokeLineSegments(ctx, lines, 6);

  // net
  CGContextSetStrokeColorWithColor(ctx, netColor.CGColor);
  CGContextSetLineWidth(ctx, 0.16f);
  CGPoint net[] = { { 0, kNetY }, { kCourtW, kNetY } };
  CGContextStrokeLineSegments(ctx, net, 2);
}

- (void)drawTargetRing:(CGContextRef)ctx
{
  CGContextSaveGState(ctx);
  CGContextSetStrokeColorWithColor(ctx, targetColor.CGColor);
  CGContextSetLineWidth(ctx, 0.08f);
  CGFloat dashes[] = { 0.25f, 0.20f };
  CGContextSetLineDash(ctx, 0, dashes, 2);
  CGContextStrokeEllipseInRect(ctx, CGRectMake(target.x - 0.75f, target.y - 0.75f, 1.5f, 1.5f));
  CGContextRestoreGState(ctx);
}

- (void)drawServeCurve:(CGContextRef)ctx
{
  if (pathTotalLength <= 0 || progress <= 0) {
    return;
  }
  CGFloat drawn = pathTotalLength * progress;

  // walk the flattened path up to the drawn length, interpolating the tip
  NSInteger i = 1;
  while (i < kPathSamples && pathLengths[i] < drawn) {
    i++;
  }
  CGFloat segment = pathLengths[i] - pathLengths[i - 1];
  CGFloat f = segment > 0 ? (drawn - pathLengths[i - 1]) / segment : 1.0f;
  f = MAX(0.0f, MIN(1.0f, f));
  CGPoint tip = CGPointMake(pathPoints[i - 1].x + (pathPoints[i].x - pathPoints[i - 1].x) * f,
                            pathPoints[i - 1].y + (pathPoints[i].y - pathPoints[i - 1].y) * f);

  CGContextSetStrokeColorWithColor(ctx, curveColor.CGColor);
  CGContextSetLineWidth(ctx, 0.14f);
  CGContextSetLineCap(ctx, kCGLineCapRound);
  CGContextSetLineJoin(ctx, kCGLineJoinRound);

  if (arrowDashed) {
    // dash pattern in court meters; the arrow head below stays solid
    CGFloat dashes[] = { 0.35f, 0.25f };
    CGContextSetLineDash(ctx, 0, dashes, 2);
  }

  CGContextBeginPath(ctx);
  CGContextMoveToPoint(ctx, pathPoints[0].x, pathPoints[0].y);
  for (NSInteger k = 1; k < i; k++) {
    CGContextAddLineToPoint(ctx, pathPoints[k].x, pathPoints[k].y);
  }
  CGContextAddLineToPoint(ctx, tip.x, tip.y);
  CGContextStrokePath(ctx);

  if (arrowDashed) {
    CGContextSetLineDash(ctx, 0, NULL, 0);
  }

  // arrow head riding on the tip of the growing curve
  CGFloat angle = atan2(pathPoints[i].y - pathPoints[i - 1].y, pathPoints[i].x - pathPoints[i - 1].x);
  CGFloat head = 0.55f;
  CGFloat spread = 0.45f; // radians

  CGContextBeginPath(ctx);
  CGContextMoveToPoint(ctx, tip.x, tip.y);
  CGContextAddLineToPoint(ctx, tip.x - head * cos(angle - spread), tip.y - head * sin(angle - spread));
  CGContextMoveToPoint(ctx, tip.x, tip.y);
  CGContextAddLineToPoint(ctx, tip.x - head * cos(angle + spread), tip.y - head * sin(angle + spread));
  CGContextStrokePath(ctx);
}

- (void)drawServerDot:(CGContextRef)ctx
{
  // expanding ring that fades out
  CGFloat radius = 0.35f + pulse * 0.95f;
  CGContextSetStrokeColorWithColor(ctx, [pulseColor colorWithAlphaComponent:(200.0 / 255.0) * (1.0f - pulse)].CGColor);
  CGContextSetLineWidth(ctx, 0.10f);
  CGContextStrokeEllipseInRect(ctx, CGRectMake(server.x - radius, server.y - radius, radius * 2, radius * 2));

  // solid core, breathing slightly
  CGFloat core = 0.30f + 0.05f * (1.0f - pulse);
  CGContextSetFillColorWithColor(ctx, coreColor.CGColor);
  CGContextFillEllipseInRect(ctx, CGRectMake(server.x - core, server.y - core, core * 2, core * 2));
}

#pragma mark - Animation lifecycle — always tied to the window, never leaked

- (void)didMoveToWindow
{
  [super didMoveToWindow];
  if (self.window != nil) {
    [self startAnimations];
  } else {
    [self stopAnimations];
  }
}

- (void)startAnimations
{
  if (displayLink != nil) {
    return;
  }
  pulseStart = pathStart = CACurrentMediaTime();
  displayLink = [CADisplayLink displayLinkWithTarget:self selector:@selector(tick:)];
  [displayLink addToRunLoop:[NSRunLoop mainRunLoop] forMode:NSRunLoopCommonModes];
}

- (void)stopAnimations
{
  [displayLink invalidate];
  displayLink = nil;
}

- (void)tick:(CADisplayLink *)link
{
  CFTimeInterval now = link.timestamp;
  pulse = (CGFloat)fmod(now - pulseStart, kPulseDuration) / kPulseDuration;

  // animate past 1.0 and clamp, so the finished curve stays visible for a beat
  CFTimeInterval cycle = [self pathDuration] * kPathOvershoot;
  progress = MIN((CGFloat)(fmod(now - pathStart, cycle) / cycle) * kPathOvershoot, 1.0f);

  [self setNeedsDisplay];
}

/** Duration for one run of the arrow along the current path, at the current speed. */
- (CFTimeInterval)pathDuration
{
  if (pathTotalLength <= 0) {
    return kPathDuration;
  }
  return MAX(0.05, pathTotalLength / arrowSpeed);
}

- (void)restartPathAnimation
{
  pathStart = CACurrentMediaTime();
  progress = 0;
  [self setNeedsDisplay];
}

- (void)dealloc
{
  [self stopAnimations];
}

@end
