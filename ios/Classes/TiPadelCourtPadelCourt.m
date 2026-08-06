/**
 * ti.padelCourt
 */

#import "TiPadelCourtPadelCourt.h"
#import "PadelCourtView.h"
#import "TiUtils.h"

@implementation TiPadelCourtPadelCourt {
  PadelCourtView *courtView;
  CGPoint serverPoint;
  CGPoint targetPoint;
}

- (instancetype)init
{
  if (self = [super init]) {
    serverPoint = CGPointMake(2.5f, 18.5f);
    targetPoint = CGPointMake(7.5f, 4.5f);
  }
  return self;
}

- (PadelCourtView *)courtView
{
  if (courtView == nil) {
    courtView = [[PadelCourtView alloc] initWithFrame:[self bounds]];
    courtView.autoresizingMask = UIViewAutoresizingFlexibleWidth | UIViewAutoresizingFlexibleHeight;
    [self addSubview:courtView];
  }
  return courtView;
}

- (void)frameSizeChanged:(CGRect)frame bounds:(CGRect)bounds
{
  [super frameSizeChanged:frame bounds:bounds];
  [TiUtils setView:[self courtView] positionRect:bounds];
}

- (void)applyServe
{
  [[self courtView] setServeWithServerX:serverPoint.x
                                serverY:serverPoint.y
                                targetX:targetPoint.x
                                targetY:targetPoint.y];
}

#pragma mark - Property mapping (called by Kroll as set<Property>_:)

- (void)setServer_:(id)value
{
  serverPoint = [self pointFromValue:value fallback:serverPoint];
  [self applyServe];
}

- (void)setTarget_:(id)value
{
  targetPoint = [self pointFromValue:value fallback:targetPoint];
  [self applyServe];
}

- (void)setCurvature_:(id)value
{
  [[self courtView] setCurvature:[TiUtils floatValue:value def:0.22f]];
}

- (void)setArrowSpeed_:(id)value
{
  [[self courtView] setArrowSpeed:[TiUtils floatValue:value def:7.5f]];
}

- (void)setLandscape_:(id)value
{
  [[self courtView] setLandscape:[TiUtils boolValue:value def:NO]];
}

- (void)setCourtColor_:(id)value
{
  UIColor *color = [[TiUtils colorValue:value] color];
  if (color != nil) {
    [[self courtView] setCourtColor:color];
  }
}

- (void)setCourtLineColor_:(id)value
{
  UIColor *color = [[TiUtils colorValue:value] color];
  if (color != nil) {
    [[self courtView] setCourtLineColor:color];
  }
}

- (void)setArrowColor_:(id)value
{
  UIColor *color = [[TiUtils colorValue:value] color];
  if (color != nil) {
    [[self courtView] setArrowColor:color];
  }
}

- (void)setArrowDashed_:(id)value
{
  [[self courtView] setArrowDashed:[TiUtils boolValue:value def:NO]];
}

#pragma mark - Helpers

- (CGPoint)pointFromValue:(id)value fallback:(CGPoint)fallback
{
  if ([value isKindOfClass:[NSArray class]] && [(NSArray *)value count] >= 2) {
    NSArray *arr = (NSArray *)value;
    return CGPointMake([TiUtils floatValue:arr[0] def:fallback.x],
                       [TiUtils floatValue:arr[1] def:fallback.y]);
  }
  return fallback;
}

@end
