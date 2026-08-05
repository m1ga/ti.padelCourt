/**
 * ti.padelCourt
 *
 * TiUIView wrapper that hosts a PadelCourtView and maps Titanium proxy
 * properties onto it. iOS counterpart of PadelCourtProxy.PadelCourtUIView
 * in the Android module.
 */

#import "TiUIView.h"

@class PadelCourtView;

@interface TiPadelCourtPadelCourt : TiUIView

/** Applies the current server/target points to the court view and restarts the serve animation. */
- (void)applyServe;

@end
