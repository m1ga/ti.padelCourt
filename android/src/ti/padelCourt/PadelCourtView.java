package ti.padelCourt;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.PointF;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * Draws a padel court, a pulsing dot at the server's position and an animated
 * curved line towards the spot the serve has to land on.
 *
 * Everything is drawn in COURT METERS (10 m wide, 20 m long). A single Matrix
 * maps that coordinate system into the view bounds, so the whole thing is
 * resolution independent and you never touch pixels in the drawing code.
 *
 * Origin (0,0) is the top-left corner of the court, y grows towards the
 * near baseline (bottom of the screen).
 */
public class PadelCourtView extends View {

    // --- court geometry in meters -------------------------------------------
    private static final float COURT_W = 10f;
    private static final float COURT_L = 20f;
    private static final float SERVICE_DEPTH = 3f;   // service line -> back glass
    private static final float NET_Y = COURT_L / 2f;

    // --- animation timing ----------------------------------------------------
    private static final long PULSE_MS = 1400L;
    private static final long PATH_MS = 2000L;
    private static final float PATH_OVERSHOOT = 1.35f; // >1 => hold at the end
    private static final float DEFAULT_ARROW_SPEED = 7.5f; // ~default path length / PATH_MS

    // --- paints (allocated once, never inside onDraw) ------------------------
    private final Paint surfacePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint netPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint corePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pulsePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint curvePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint targetPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    // --- reusable geometry ---------------------------------------------------
    private final Matrix courtMatrix = new Matrix();
    private final RectF courtRect = new RectF(0f, 0f, COURT_W, COURT_L);
    private final RectF landscapeRect = new RectF(0f, 0f, COURT_L, COURT_W);
    private final RectF viewport = new RectF();

    private final Path servePath = new Path();
    private final Path visiblePath = new Path();
    private final Path arrowPath = new Path();
    private final PathMeasure pathMeasure = new PathMeasure();
    private float pathLength;             // cached from pathMeasure, updated in buildServePath()
    private final float[] pos = new float[2];
    private final float[] tan = new float[2];

    // --- state ---------------------------------------------------------------
    private final PointF server = new PointF(2.5f, 18.5f);
    private final PointF target = new PointF(7.5f, 4.5f);
    private float curvature = 0.22f;      // sideways bow of the serve line
    private float arrowSpeed = DEFAULT_ARROW_SPEED; // court meters per second
    private boolean landscape = false;    // rotate the court 90° (length runs horizontally)
    private boolean arrowDashed = false;  // draw the serve curve as a dashed line

    // dash pattern in court meters; the arrow head always stays solid
    private static final DashPathEffect ARROW_DASH =
            new DashPathEffect(new float[]{0.35f, 0.25f}, 0f);

    private float pulse;                  // 0..1, restarts every cycle
    private float progress;               // 0..1, how much of the curve is drawn

    private ValueAnimator pulseAnim;
    private ValueAnimator pathAnim;

    public PadelCourtView(Context context) {
        super(context);
        init();
    }

    public PadelCourtView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public PadelCourtView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        surfacePaint.setStyle(Paint.Style.FILL);
        surfacePaint.setColor(Color.parseColor("#1B4B73"));

        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setColor(Color.parseColor("#E8EFF5"));
        linePaint.setStrokeWidth(0.09f);          // 9 cm, like real court lines

        netPaint.setStyle(Paint.Style.STROKE);
        netPaint.setColor(Color.parseColor("#0D2A42"));
        netPaint.setStrokeWidth(0.16f);

        corePaint.setStyle(Paint.Style.FILL);
        corePaint.setColor(Color.parseColor("#FFD24A"));

        pulsePaint.setStyle(Paint.Style.STROKE);
        pulsePaint.setColor(Color.parseColor("#FFD24A"));
        pulsePaint.setStrokeWidth(0.10f);

        curvePaint.setStyle(Paint.Style.STROKE);
        curvePaint.setColor(Color.parseColor("#FFD24A"));
        curvePaint.setStrokeWidth(0.14f);
        curvePaint.setStrokeCap(Paint.Cap.ROUND);
        curvePaint.setStrokeJoin(Paint.Join.ROUND);

        targetPaint.setStyle(Paint.Style.STROKE);
        targetPaint.setColor(Color.parseColor("#FFD24A"));
        targetPaint.setAlpha(140);
        targetPaint.setStrokeWidth(0.08f);
        targetPaint.setPathEffect(new DashPathEffect(new float[]{0.25f, 0.20f}, 0f));

        buildServePath();
    }

    // -------------------------------------------------------------------------
    // Public API
    // -------------------------------------------------------------------------

    /** Positions are in court meters: x in 0..10, y in 0..20. */
    public void setServe(float serverX, float serverY, float targetX, float targetY) {
        server.set(serverX, serverY);
        target.set(targetX, targetY);
        buildServePath();
        restartPathAnimation();
    }

    /** 0 = straight line, ~0.3 = strongly bowed. Negative bows the other way. */
    public void setCurvature(float curvature) {
        this.curvature = curvature;
        buildServePath();
        invalidate();
    }

    /**
     * How fast the arrow travels along the curve, in court meters per second.
     * The animation duration adapts to the path length. Values <= 0 are ignored.
     */
    public void setArrowSpeed(float metersPerSecond) {
        if (metersPerSecond <= 0f) return;
        arrowSpeed = metersPerSecond;
        restartPathAnimation();
    }

    /** Fill color of the court surface. */
    public void setCourtColor(int color) {
        surfacePaint.setColor(color);
        invalidate();
    }

    /** Color of the court lines (outline, service lines, centre line). */
    public void setCourtLineColor(int color) {
        linePaint.setColor(color);
        invalidate();
    }

    /** Color of the animated serve curve and its arrow head. */
    public void setArrowColor(int color) {
        curvePaint.setColor(color);
        invalidate();
    }

    /** true draws the serve curve as a dashed line; the arrow head stays solid. */
    public void setArrowDashed(boolean dashed) {
        if (this.arrowDashed == dashed) return;
        this.arrowDashed = dashed;
        invalidate();
    }

    /**
     * true rotates the whole court 90° so its length runs horizontally.
     * Court coordinates keep their meaning: y=20 (near baseline) ends up on
     * the left, y=0 (far baseline) on the right.
     */
    public void setLandscape(boolean landscape) {
        if (this.landscape == landscape) return;
        this.landscape = landscape;
        updateCourtMatrix();
        invalidate();
    }

    // -------------------------------------------------------------------------
    // Geometry
    // -------------------------------------------------------------------------

    private void buildServePath() {
        float dx = target.x - server.x;
        float dy = target.y - server.y;
        float len = (float) Math.hypot(dx, dy);
        if (len < 0.0001f) {
            servePath.rewind();
            pathMeasure.setPath(servePath, false);
            pathLength = 0f;
            return;
        }
        // control point = midpoint pushed along the perpendicular
        float midX = (server.x + target.x) / 2f;
        float midY = (server.y + target.y) / 2f;
        float perpX = -dy / len;
        float perpY = dx / len;
        float bow = len * curvature;

        servePath.rewind();
        servePath.moveTo(server.x, server.y);
        servePath.quadTo(midX + perpX * bow, midY + perpY * bow, target.x, target.y);

        // measure once here instead of on every frame
        pathMeasure.setPath(servePath, false);
        pathLength = pathMeasure.getLength();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        super.onSizeChanged(w, h, oldW, oldH);
        float padding = 0.04f * Math.min(w, h);
        viewport.set(getPaddingLeft() + padding,
                getPaddingTop() + padding,
                w - getPaddingRight() - padding,
                h - getPaddingBottom() - padding);
        updateCourtMatrix();
    }

    private void updateCourtMatrix() {
        if (viewport.isEmpty()) return;
        if (landscape) {
            // fit the rotated 20x10 bounds, then map court coords (x,y) -> (20-y, x)
            // so the near baseline (y=20) lands on the left edge
            courtMatrix.setRectToRect(landscapeRect, viewport, Matrix.ScaleToFit.CENTER);
            courtMatrix.preTranslate(COURT_L, 0f);
            courtMatrix.preRotate(90f);
        } else {
            // CENTER keeps the 1:2 aspect ratio of the court intact
            courtMatrix.setRectToRect(courtRect, viewport, Matrix.ScaleToFit.CENTER);
        }
    }

    // -------------------------------------------------------------------------
    // Drawing
    // -------------------------------------------------------------------------

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int save = canvas.save();
        canvas.concat(courtMatrix);     // from here on: 1 unit == 1 meter

        drawCourt(canvas);
        drawTargetRing(canvas);
        drawServeCurve(canvas);
        drawServerDot(canvas);

        canvas.restoreToCount(save);
    }

    private void drawCourt(Canvas canvas) {
        canvas.drawRect(courtRect, surfacePaint);
        canvas.drawRect(courtRect, linePaint);

        // net
        canvas.drawLine(0f, NET_Y, COURT_W, NET_Y, netPaint);

        // service lines, 3 m in front of each back glass
        canvas.drawLine(0f, SERVICE_DEPTH, COURT_W, SERVICE_DEPTH, linePaint);
        canvas.drawLine(0f, COURT_L - SERVICE_DEPTH, COURT_W, COURT_L - SERVICE_DEPTH, linePaint);

        // centre service line, only between the two service lines
        canvas.drawLine(COURT_W / 2f, SERVICE_DEPTH, COURT_W / 2f, COURT_L - SERVICE_DEPTH, linePaint);
    }

    private void drawTargetRing(Canvas canvas) {
        canvas.drawCircle(target.x, target.y, 0.75f, targetPaint);
    }

    private void drawServeCurve(Canvas canvas) {
        if (pathLength <= 0f || progress <= 0f) return;

        float drawn = pathLength * progress;

        visiblePath.rewind();
        pathMeasure.getSegment(0f, drawn, visiblePath, true);
        curvePaint.setPathEffect(arrowDashed ? ARROW_DASH : null);
        canvas.drawPath(visiblePath, curvePaint);
        curvePaint.setPathEffect(null);

        // arrow head riding on the tip of the growing curve
        if (pathMeasure.getPosTan(drawn, pos, tan)) {
            float angle = (float) Math.atan2(tan[1], tan[0]);
            float head = 0.55f;
            float spread = 0.45f; // radians

            arrowPath.rewind();
            arrowPath.moveTo(pos[0], pos[1]);
            arrowPath.lineTo(pos[0] - head * (float) Math.cos(angle - spread),
                    pos[1] - head * (float) Math.sin(angle - spread));
            arrowPath.moveTo(pos[0], pos[1]);
            arrowPath.lineTo(pos[0] - head * (float) Math.cos(angle + spread),
                    pos[1] - head * (float) Math.sin(angle + spread));
            canvas.drawPath(arrowPath, curvePaint);
        }
    }

    private void drawServerDot(Canvas canvas) {
        // expanding ring that fades out
        float radius = 0.35f + pulse * 0.95f;
        pulsePaint.setAlpha((int) (200 * (1f - pulse)));
        canvas.drawCircle(server.x, server.y, radius, pulsePaint);

        // solid core, breathing slightly
        canvas.drawCircle(server.x, server.y, 0.30f + 0.05f * (1f - pulse), corePaint);
    }

    // -------------------------------------------------------------------------
    // Animation lifecycle — always tied to the window, never leaked
    // -------------------------------------------------------------------------

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        updateAnimationState();
    }

    @Override
    protected void onDetachedFromWindow() {
        stopAnimations();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        updateAnimationState();
    }

    // fires when another window covers this one or the app goes to background;
    // without this the animators would keep ticking at 60 fps for an invisible view
    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        updateAnimationState();
    }

    /** Run the animators only while the view is attached and actually on screen. */
    private void updateAnimationState() {
        if (isAttachedToWindow() && isShown() && getWindowVisibility() == VISIBLE) {
            startAnimations();
        } else {
            stopAnimations();
        }
    }

    private void startAnimations() {
        if (pulseAnim == null) {
            pulseAnim = ValueAnimator.ofFloat(0f, 1f);
            pulseAnim.setDuration(PULSE_MS);
            pulseAnim.setInterpolator(new LinearInterpolator());
            pulseAnim.setRepeatCount(ValueAnimator.INFINITE);
            pulseAnim.setRepeatMode(ValueAnimator.RESTART);
            pulseAnim.addUpdateListener(a -> {
                pulse = (float) a.getAnimatedValue();
                postInvalidateOnAnimation();
            });
        }
        if (!pulseAnim.isStarted()) pulseAnim.start();

        if (pathAnim == null) {
            // animate past 1.0 and clamp, so the finished curve stays visible for a beat
            pathAnim = ValueAnimator.ofFloat(0f, PATH_OVERSHOOT);
            pathAnim.setInterpolator(new LinearInterpolator());
            pathAnim.setRepeatCount(ValueAnimator.INFINITE);
            pathAnim.setRepeatMode(ValueAnimator.RESTART);
            pathAnim.addUpdateListener(a -> {
                progress = Math.min((float) a.getAnimatedValue(), 1f);
                postInvalidateOnAnimation();
            });
        }
        if (!pathAnim.isStarted()) {
            // always recompute: the serve or the speed may have changed while we were stopped
            pathAnim.setDuration((long) (pathDurationMs() * PATH_OVERSHOOT));
            pathAnim.start();
        }
    }

    private void stopAnimations() {
        if (pulseAnim != null) pulseAnim.cancel();
        if (pathAnim != null) pathAnim.cancel();
    }

    /** Duration for one run of the arrow along the current path, at the current speed. */
    private long pathDurationMs() {
        if (pathLength <= 0f) return PATH_MS;
        return Math.max(50L, (long) (pathLength / arrowSpeed * 1000f));
    }

    private void restartPathAnimation() {
        if (pathAnim != null && pathAnim.isStarted()) {
            pathAnim.cancel();
            pathAnim.setDuration((long) (pathDurationMs() * PATH_OVERSHOOT));
            pathAnim.start();
        } else {
            invalidate();
        }
    }
}
