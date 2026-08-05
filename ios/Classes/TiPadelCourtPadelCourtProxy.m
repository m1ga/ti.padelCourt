/**
 * ti.padelCourt
 */

#import "TiPadelCourtPadelCourtProxy.h"
#import "TiBase.h"

@implementation TiPadelCourtPadelCourtProxy

- (NSString *)apiName
{
  return @"Ti.PadelCourt.PadelCourt";
}

// fill the parent by default, like the Android view (autoFillsWidth/Height)
- (TiDimension)defaultAutoWidthBehavior:(id)unused
{
  return TiDimensionAutoFill;
}

- (TiDimension)defaultAutoHeightBehavior:(id)unused
{
  return TiDimensionAutoFill;
}

- (void)setServe:(id)args
{
  ENSURE_TYPE(args, NSArray);
  ENSURE_ARG_COUNT(args, 4);

  // route through properties so the view is updated on the UI thread
  [self replaceValue:@[ args[0], args[1] ] forKey:@"server" notification:YES];
  [self replaceValue:@[ args[2], args[3] ] forKey:@"target" notification:YES];
}

@end
