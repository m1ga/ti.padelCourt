# ti.padelCourt

<img src="screenshot.png"/>

Titanium (Android + iOS) module that draws a padel court with a pulsing server dot and an animated, curved serve line towards a target spot.

All positions are in **court meters**: `x` 0..10 (width), `y` 0..20 (length). `(0,0)` is the top-left corner, `y = 20` is the near baseline.

## Usage

```js
import PadelCourt from 'ti.padelCourt';

const win = Ti.UI.createWindow({ backgroundColor: '#0A1E30' });

const court = PadelCourt.createPadelCourt({
	server: [2.5, 18.5],
	target: [7.5, 4.5],
	curvature: 0.22,
	arrowSpeed: 7.5,
	landscape: false
});
win.add(court);
win.open();

// later:
court.setServe(7.5, 18.5, 2.5, 4.5);
court.curvature = -0.22;
```

## PadelCourt View

### Properties

| Property | Type | Default | Description |
|---|---|---|---|
| `server` | `[x, y]` | `[2.5, 18.5]` | Server position in court meters. |
| `target` | `[x, y]` | `[7.5, 4.5]` | Spot the serve lands on (shown as dashed ring). |
| `curvature` | Number | `0.22` | Sideways bow of the serve line. `0` = straight, negative bows the other way. |
| `arrowSpeed` | Number | `7.5` | Arrow speed along the curve in court meters per second. Values `<= 0` are ignored. |
| `landscape` | Boolean | `false` | `true` rotates the court 90° so its length runs horizontally (near baseline on the left). |
| `courtColor` | Color | `'#1B4B73'` | Fill color of the court surface. |
| `courtLineColor` | Color | `'#E8EFF5'` | Color of the court lines. |
| `arrowColor` | Color | `'#FFD24A'` | Color of the serve curve and arrow head. |
| `arrowDashed` | Boolean | `false` | `true` draws the serve curve as a dashed line; the arrow head stays solid. |

All properties can be set at creation and changed at runtime.

### Methods

| Method | Description |
|---|---|
| `setServe(serverX, serverY, targetX, targetY)` | Sets server and target in one call and restarts the serve animation. |

## Build

```sh
# Android
cd android
ti build -p android --build-only

# iOS
cd ios
ti build -p ios --build-only
```
