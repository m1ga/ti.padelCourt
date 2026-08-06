/**
 * ti.padelCourt
 *
 * Draws a padel court, a pulsing dot at the server's position and an animated
 * curved line towards the spot the serve has to land on.
 *
 * Everything is drawn in COURT METERS (10 m wide, 20 m long). A single
 * CGAffineTransform maps that coordinate system into the view bounds, so the
 * whole thing is resolution independent and you never touch pixels in the
 * drawing code.
 *
 * Origin (0,0) is the top-left corner of the court, y grows towards the
 * near baseline (bottom of the screen).
 */

#import <UIKit/UIKit.h>

@interface PadelCourtView : UIView

/** Positions are in court meters: x in 0..10, y in 0..20. */
- (void)setServeWithServerX:(CGFloat)serverX
                    serverY:(CGFloat)serverY
                    targetX:(CGFloat)targetX
                    targetY:(CGFloat)targetY;

/** 0 = straight line, ~0.3 = strongly bowed. Negative bows the other way. */
- (void)setCurvature:(CGFloat)curvature;

/**
 * How fast the arrow travels along the curve, in court meters per second.
 * The animation duration adapts to the path length. Values <= 0 are ignored.
 */
- (void)setArrowSpeed:(CGFloat)metersPerSecond;

/**
 * YES rotates the whole court 90° so its length runs horizontally.
 * Court coordinates keep their meaning: y=20 (near baseline) ends up on
 * the left, y=0 (far baseline) on the right.
 */
- (void)setLandscape:(BOOL)landscape;

/** Fill color of the court surface. */
- (void)setCourtColor:(UIColor *)color;

/** Color of the court lines (outline, service lines, centre line). */
- (void)setCourtLineColor:(UIColor *)color;

/** Color of the animated serve curve and its arrow head. */
- (void)setArrowColor:(UIColor *)color;

/** YES draws the serve curve as a dashed line; the arrow head stays solid. */
- (void)setArrowDashed:(BOOL)dashed;

@end
