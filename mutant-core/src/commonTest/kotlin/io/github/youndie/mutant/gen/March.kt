package io.github.youndie.mutant.gen

/** The lines of [fd] at level [iso], in arrays of their own, for a test to keep: [marched] lends its out. */
internal fun march(
    fd: DistanceField,
    iso: Double,
): IsoLines {
    val m = March()
    m.lines(fd, fd.values, iso)
    return IsoLines(m.xs, m.ys, m.starts, fd, iso, m.count)
}
