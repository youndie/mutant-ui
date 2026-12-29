---
id: B-294
title: "A menu opens on an iPhone without waking the keyboard"
status: open
priority: P2
size: S
stage: stage-7-smooth
blocked_by: []
---

# B-294 — A menu opens on an iPhone without waking the keyboard

The one kind of twenty the iPhone 17 does not hold ([B-287](B-287-less-garbage-on-ios.md), 2026-12-29). Two frames of a menu are late, the same two each time: the first after the tap, 25 ms of the main thread's work where a frame is 8.3, and the one its
window is taken away in, 216 ms after it is let go, with 20.

**It is not the menu's picture.** Menus alone, opened and closed on the simulator with the main thread sampled every millisecond (`logs/b-294/`), by samples:

| | opening: `PopupLayout` | closing: `IosComposeSceneLayer.close` |
|---|---|---|
| in all | 164 | 161 |
| of it UIKit's keyboard: `becomeFirstResponder`, `resignFirstResponder` and the input views loaded again | 104 | 83 |

A popup on iOS is a layer with a view of its own. One that asks for the focus (`PopupProperties(focusable = true)`) is made UIKit's first responder at once, and UIKit then tells the keyboard's service of it, waiting for its answer. The kit's tooltip is a popup too, does not ask for the focus, and is held.

- **What asks for the focus**: the arrow keys and Escape in a menu, and the presses beside it kept from what is under it. The second has a property of its own since Compose 1.13, `consumePointerInputOutside`. The first needs keys: an iPhone has none unless some are connected.
- **The first thing to try**: on iOS the menu's popup asks for the focus only where a hardware keyboard is connected (`GCKeyboard.coalescedKeyboard`), and keeps the presses beside it by the other property.
- **To find first**: whether VoiceOver still goes into a menu that has not asked, and goes back to its button after it; whether a text field that is being typed in keeps its keyboard under a menu, and what it does today.
- Rejected: asking for the focus a few frames later. The layer is told once, when it is made, whether it may ever be the first responder.
- It is Compose's to make cheaper for everybody; whether it is told there is the owner's word.

- AC:
  - on the iPhone 17 `Menu` is held, in three runs with [B-287](B-287-less-garbage-on-ios.md)'s
  - with a keyboard connected the arrows, Enter and Escape do in a menu what they did
  - VoiceOver reads the rows of an open menu, and a press beside it closes it and presses nothing else
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantMenu.kt`
