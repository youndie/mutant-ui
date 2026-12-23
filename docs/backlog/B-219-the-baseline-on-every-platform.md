---
id: B-219
title: "The motion baseline on every platform"
status: open
priority: P0
size: M
stage: stage-7-smooth
blocked_by: [B-216, B-217, B-218]
---

# B-219 — The motion baseline on every platform

Where the kit stands against [B-245](B-245-the-bar-for-smooth-motion.md) is not known, so what to fix first is a guess.

- **The decision.** One round of the motion bench over the whole matrix at one commit, and the red cells become items
  here, in the order of what a user meets: a press and a scroll before a picker. The items below that name a cause found
  by reading (B-222 to B-227) are re-ranked by it; one whose gesture is green everywhere is dropped, not built.
- For each red cell, a profile of that gesture on that host, so its item starts from where the time goes.
- **Order.** The Mac's hosts with nothing building; the phones cool, on mains, battery temperature before and after.

- AC: a table host × gesture with held, not held or void in every cell; raw logs in this item's directory under `logs/`;
  an item or a named existing item for every red cell.
- Anchors: `logs/README.md`
