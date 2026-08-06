// Test harness for ti.padelCourt: renders the animated padel court view.

import ti_padelcourt from 'ti.padelCourt';
const win = Ti.UI.createWindow({ backgroundColor: '#0A1E30' });

const court = ti_padelcourt.createPadelCourt({
	// court meters: x 0..10, y 0..20
	server: [2.5, 18.5],
	target: [7.5, 4.5],
	curvature: 0.22,
	arrowSpeed: 15, // court meters per second
	landscape: true, // rotate the court 90°: length runs horizontally
	//courtColor: '#2E6B4F', // green court to show off the color options
	//courtLineColor: '#FFFFFF',
	//arrowColor: '#FF7A3C',
	arrowDashed: true, // draw the serve curve as a dashed line

	top: 40,
	bottom: 40,
	left: 20,
	right: 20
});
win.add(court);

// alternate the serve side every few seconds to exercise setServe();
// the left serve is a slow lob, the right one a fast drive
let fromLeft = true;
setInterval(() => {
	fromLeft = !fromLeft;
	if (fromLeft) {
		court.arrowSpeed = 15;
		court.curvature = 0.22;
		court.setServe(2.5, 18.5, 7.5, 4.5);
	} else {
		court.arrowSpeed = 15;
		court.curvature = -0.22;
		court.setServe(7.5, 18.5, 2.5, 4.5);
	}
}, 3000);

win.open();
