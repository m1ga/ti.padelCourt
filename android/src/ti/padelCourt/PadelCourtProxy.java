package ti.padelCourt;

import org.appcelerator.kroll.KrollDict;
import org.appcelerator.kroll.KrollProxy;
import org.appcelerator.kroll.annotations.Kroll;
import org.appcelerator.titanium.proxy.TiViewProxy;
import org.appcelerator.titanium.util.TiConvert;
import org.appcelerator.titanium.view.TiUIView;

import android.app.Activity;

/**
 * Exposes PadelCourtView to JavaScript:
 *
 *   var PadelCourt = require('ti.padelCourt');
 *   var court = PadelCourt.createPadelCourt({
 *       server: [2.5, 18.5],   // court meters, x 0..10, y 0..20
 *       target: [7.5, 4.5],
 *       curvature: 0.22,
 *       arrowSpeed: 7.5,       // court meters per second
 *       landscape: false,      // true rotates the court 90° (length horizontal)
 *       courtColor: '#1B4B73',
 *       courtLineColor: '#E8EFF5',
 *       arrowColor: '#FFD24A',
 *       arrowDashed: false     // true draws the serve curve as a dashed line
 *   });
 *   win.add(court);
 *
 *   // later:
 *   court.setServe(7.5, 18.5, 2.5, 4.5);
 *   court.curvature = -0.2;
 */
@Kroll.proxy(creatableInModule = TiPadelCourtModule.class)
public class PadelCourtProxy extends TiViewProxy
{
	private static final String PROPERTY_SERVER = "server";
	private static final String PROPERTY_TARGET = "target";
	private static final String PROPERTY_CURVATURE = "curvature";
	private static final String PROPERTY_ARROW_SPEED = "arrowSpeed";
	private static final String PROPERTY_LANDSCAPE = "landscape";
	private static final String PROPERTY_COURT_COLOR = "courtColor";
	private static final String PROPERTY_COURT_LINE_COLOR = "courtLineColor";
	private static final String PROPERTY_ARROW_COLOR = "arrowColor";
	private static final String PROPERTY_ARROW_DASHED = "arrowDashed";

	private class PadelCourtUIView extends TiUIView
	{
		private final PadelCourtView courtView;

		public PadelCourtUIView(TiViewProxy proxy)
		{
			super(proxy);
			courtView = new PadelCourtView(proxy.getActivity());
			setNativeView(courtView);
		}

		@Override
		public void processProperties(KrollDict d)
		{
			super.processProperties(d);

			if (d.containsKey(PROPERTY_CURVATURE)) {
				courtView.setCurvature(TiConvert.toFloat(d.get(PROPERTY_CURVATURE)));
			}
			if (d.containsKey(PROPERTY_ARROW_SPEED)) {
				courtView.setArrowSpeed(TiConvert.toFloat(d.get(PROPERTY_ARROW_SPEED)));
			}
			if (d.containsKey(PROPERTY_LANDSCAPE)) {
				courtView.setLandscape(TiConvert.toBoolean(d.get(PROPERTY_LANDSCAPE)));
			}
			if (d.containsKey(PROPERTY_COURT_COLOR)) {
				courtView.setCourtColor(toColor(d.get(PROPERTY_COURT_COLOR)));
			}
			if (d.containsKey(PROPERTY_COURT_LINE_COLOR)) {
				courtView.setCourtLineColor(toColor(d.get(PROPERTY_COURT_LINE_COLOR)));
			}
			if (d.containsKey(PROPERTY_ARROW_COLOR)) {
				courtView.setArrowColor(toColor(d.get(PROPERTY_ARROW_COLOR)));
			}
			if (d.containsKey(PROPERTY_ARROW_DASHED)) {
				courtView.setArrowDashed(TiConvert.toBoolean(d.get(PROPERTY_ARROW_DASHED)));
			}
			if (d.containsKey(PROPERTY_SERVER) || d.containsKey(PROPERTY_TARGET)) {
				applyServe();
			}
		}

		@Override
		public void propertyChanged(String key, Object oldValue, Object newValue, KrollProxy proxy)
		{
			if (PROPERTY_CURVATURE.equals(key)) {
				courtView.setCurvature(TiConvert.toFloat(newValue));
			} else if (PROPERTY_ARROW_SPEED.equals(key)) {
				courtView.setArrowSpeed(TiConvert.toFloat(newValue));
			} else if (PROPERTY_LANDSCAPE.equals(key)) {
				courtView.setLandscape(TiConvert.toBoolean(newValue));
			} else if (PROPERTY_COURT_COLOR.equals(key)) {
				courtView.setCourtColor(toColor(newValue));
			} else if (PROPERTY_COURT_LINE_COLOR.equals(key)) {
				courtView.setCourtLineColor(toColor(newValue));
			} else if (PROPERTY_ARROW_COLOR.equals(key)) {
				courtView.setArrowColor(toColor(newValue));
			} else if (PROPERTY_ARROW_DASHED.equals(key)) {
				courtView.setArrowDashed(TiConvert.toBoolean(newValue));
			} else if (PROPERTY_SERVER.equals(key) || PROPERTY_TARGET.equals(key)) {
				applyServe();
			} else {
				super.propertyChanged(key, oldValue, newValue, proxy);
			}
		}

		private void applyServe()
		{
			float[] server = toPoint(getProperty(PROPERTY_SERVER), 2.5f, 18.5f);
			float[] target = toPoint(getProperty(PROPERTY_TARGET), 7.5f, 4.5f);
			courtView.setServe(server[0], server[1], target[0], target[1]);
		}

		// accepts anything Titanium considers a color: '#RRGGBB', named colors, semantic colors
		private int toColor(Object value)
		{
			return TiConvert.toColor(value, courtView.getContext());
		}
	}

	@Override
	public TiUIView createView(Activity activity)
	{
		TiUIView view = new PadelCourtUIView(this);
		view.getLayoutParams().autoFillsHeight = true;
		view.getLayoutParams().autoFillsWidth = true;
		return view;
	}

	// Convenience method: court.setServe(serverX, serverY, targetX, targetY)
	// Routes through properties so the view is updated on the UI thread.
	@Kroll.method
	public void setServe(float serverX, float serverY, float targetX, float targetY)
	{
		setProperty(PROPERTY_SERVER, new Object[] { serverX, serverY });
		setPropertyAndFire(PROPERTY_TARGET, new Object[] { targetX, targetY });
	}

	private static float[] toPoint(Object value, float defaultX, float defaultY)
	{
		if (value instanceof Object[]) {
			Object[] arr = (Object[]) value;
			if (arr.length >= 2) {
				return new float[] { TiConvert.toFloat(arr[0]), TiConvert.toFloat(arr[1]) };
			}
		}
		return new float[] { defaultX, defaultY };
	}
}
