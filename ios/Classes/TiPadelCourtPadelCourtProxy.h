/**
 * ti.padelCourt
 *
 * Exposes PadelCourtView to JavaScript:
 *
 *   import PadelCourt from 'ti.padelCourt';
 *   const court = PadelCourt.createPadelCourt({
 *       server: [2.5, 18.5],   // court meters, x 0..10, y 0..20
 *       target: [7.5, 4.5],
 *       curvature: 0.22,
 *       arrowSpeed: 7.5,       // court meters per second
 *       landscape: false,      // true rotates the court 90° (length horizontal)
 *       courtColor: '#1B4B73',
 *       courtLineColor: '#E8EFF5',
 *       arrowColor: '#FFD24A'
 *   });
 *   win.add(court);
 *
 *   // later:
 *   court.setServe(7.5, 18.5, 2.5, 4.5);
 *   court.curvature = -0.2;
 */

#import "TiViewProxy.h"

@interface TiPadelCourtPadelCourtProxy : TiViewProxy

/** Convenience method: court.setServe(serverX, serverY, targetX, targetY) */
- (void)setServe:(id)args;

@end
