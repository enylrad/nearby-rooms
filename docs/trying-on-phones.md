# Trying it between phones

The tests try what a room does with links that always reach each other. What a radio does is only seen between real
phones: this is what to try with [the sample](../sample/README.md), and what each step should show. It is the list for
a change in a radio, and for the rehearsal before a [release](RELEASING.md).

## What it takes

- **Two real phones**, and a third for the steps that say so. An emulator reaches no other phone, and the iOS simulator
  only reaches a real phone over the Wi-Fi network of its Mac.
- **The same build of the sample on each.** Phones with another version of the messages don't meet: the one that asks
  is told `That phone has another version of the app or of the library.`
- **A name for each**, written at the start, so that the list of members tells them apart.

The start says how the radio is. It has to read `Radio ready` on every phone before a room is tried.

## The radio

| Do | See |
| --- | --- |
| Open the sample for the first time | `Permission missing`, with `Allow`. After allowing, `Radio ready` |
| Turn Bluetooth off, come back to the sample | `Bluetooth is off` |
| Turn it on, and press `Check again` if it still says so | `Radio ready`, and the rooms around show up by themselves |

## A room

One phone is the host, the other the guest.

| Do | See |
| --- | --- |
| Host: `Create a room`, then `Create` | The room, with `Members · 1` and `You host it · the door is open` |
| Guest: wait at the start | The room under `Rooms around`, within some seconds |
| Guest: `Join` | `Waiting for the host…`, then the room. Both phones show `Members · 2` |
| Each one sends a text | The other reads it, under the name of who sent it |
| With a third phone in: choose one member in place of `Everyone`, and send | Only that member reads it |
| Turn a phone, or go to another app and come back | The room is still there, with what was said |

## With the phone locked

One phone is locked and unplugged, and the other writes to it. Take the times from the notifications, and from the one
that says that the room closed if it comes. Try the locked phone as the guest and as the host.

| Do | See |
| --- | --- |
| Come into a room for the first time | The phone asks whether the sample may send notifications: allow it |
| Android: look at the notifications while in the room | One that stays, with the name of the room |
| Lock the phone, and write to it after 1, 10 and 60 minutes | A notification each time, within some seconds |
| Unlock it and open the sample | The room, with all that was said, and no notification left |
| Android: leave the room | The notification that stayed is gone |
| The same with an iPhone or an iPad, Wi-Fi off on both phones | The same, but for the notification that stays |
| The same with both on one Wi-Fi network | Write down what happens: nothing in iOS wakes an app up for that |

## Leaving, and dropping

A member who leaves says so, and one who drops says nothing: the host finds out when their phone has been silent for
some twenty seconds, or sooner when the radio notices by itself.

| Do | See |
| --- | --- |
| Guest: the arrow of the room, or the back of Android | The start. The host shows `Members · 1` at once |
| Guest: join again | A newcomer, last on the list. What they said before reads `Someone who left` until then |
| Guest: close the app from the recent ones, the door open | They leave the host's list, within some twenty seconds |
| The same, in a room whose seats wait `1 min` | `Not connected, the seat waits`. Joining in that minute gives it back |
| Host: the arrow of the room | Guest: `The host left, and the room closed for everyone.`, over the room as it was |
| Host: close the app from the recent ones | Guest: `The host is out of reach.`, within some twenty seconds |
| Walk away with one phone until it is out of range | The same as closing its app, for the one that stays |

## The door

Whoever the door keeps out is told `The door is closed, or the code is not the one the room asks for.`

| Do | See |
| --- | --- |
| Host: `Close the door`. A third phone asks to join | It is told that the door is closed |
| Guest: close the app, the door closed | `Not connected, the seat waits`, for as long as the room lasts |
| That guest opens the app and joins | Their seat, in the place they had on the list |
| Guest: leave with the arrow, the door closed, and join again | They are let in |
| The same, after the host presses `Forget who left` | They are told that the door is closed |
| The same, in a room created without `Who leaves may return` | The same refusal, with no need to forget anybody |

## What a host can do, and the other rules

| Do | See |
| --- | --- |
| Host: `Send away` on the guest | Guest: `The host sent you away.` Host: the guest under `Sent away · 1` |
| That guest asks to join again | `The host sent you away from that room.` |
| Host: `Let back`, and the guest asks again | They are let in |
| A room for 2 members, and a third phone asks to join | `The room is full.` |
| A room with an entry code. A guest asks with none, or with another | The same refusal as a closed door |
| The guest writes the code at the start, and asks again | They are let in |
| Two guests in a room where guests reach `Only the host` | The host reads what one sends. The other guest doesn't |

## Each way to reach a phone

Phones reach each other by Bluetooth, or by the Wi-Fi network both are on, and the library does not say which one a
room took.

- **Bluetooth alone**: Wi-Fi off on both phones. At times a room does not show up that way: see
  [what is known](ios.md#in-a-room-with-android-phones) of a room with both kinds of phone.
- **The same Wi-Fi network**: both phones on it. Bluetooth stays on, since the radio is not ready without it, so this
  way can't be tried alone.

With an iPhone or an iPad in the room, try each side as the host.

## Saying what was tried

Write in the pull request which phones were in the room, with their version of Android or iOS, which steps were done
and which were not. [The guide for Android](android.md#what-it-has-been-tried-on) and
[the one for iOS](ios.md#in-a-room-with-android-phones) say what has been tried so far: a trial on something new, such
as an older Android or an iPhone, goes there too.
