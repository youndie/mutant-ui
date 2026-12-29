// B-293: Compose gives its canvas a size again on every resize of the visual viewport, the size it has too, and a canvas that is given a size
// is wiped. A keyboard coming up on an iPhone is a dozen such resizes: whatever Safari shows before the next frame is an empty page. A size
// the canvas has already is not given to it again.
for (const side of ['width', 'height']) {
  const own = Object.getOwnPropertyDescriptor(HTMLCanvasElement.prototype, side);
  Object.defineProperty(HTMLCanvasElement.prototype, side, {
    ...own,
    set(value) {
      if (own.get.call(this) !== Math.trunc(value)) own.set.call(this, value);
    },
  });
}

// While two fingers scale the page Safari tells of every step of it, and on each Compose makes its canvas anew and lays the whole page out
// again, dozens of times a second. Compose hears of the scale once it stands: until then the browser scales the picture there is.
{
  const view = window.visualViewport;
  const STANDS_MS = 150, LONGEST_MS = 1000;
  let told = view.scale, fingers = 0, timer = 0, since = 0, telling = false;
  const tell = () => {
    if (fingers > 1 && performance.now() - since < LONGEST_MS) {
      timer = setTimeout(tell, STANDS_MS);
      return;
    }
    timer = 0;
    told = view.scale;
    telling = true;
    view.dispatchEvent(new Event('resize'));
    telling = false;
  };
  view.addEventListener('resize', (event) => {
    if (telling || (view.scale === told && !timer)) return;
    event.stopImmediatePropagation();
    since = performance.now();
    clearTimeout(timer);
    timer = setTimeout(tell, STANDS_MS);
  });
  for (const type of ['touchstart', 'touchend', 'touchcancel']) {
    window.addEventListener(type, (event) => { fingers = event.touches.length; }, { capture: true, passive: true });
  }
}
