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
