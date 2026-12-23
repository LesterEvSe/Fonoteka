# Name, icon and colors

## Name

The app is called **Fonoteka** on the phone. A *fonoteka* (фонотека) is a collection of sound recordings that somebody keeps, puts in order and listens to.

That is what the app does: it loads music, keeps it on the phone, sorts it into playlists and plays it. The name also leaves room for more information about the songs later. A name like "Player" would describe only one part.

The word is easy to say, and close forms of it exist in many languages: *фонотека*, *fonoteca*, *phonothèque*.

The folder, the code and the app ID `app.musicapp` keep the working name MusicApp. Changing the ID would make a new app for Android, without the music of the old one.

## Icon

| Part | Meaning |
|---|---|
| Two records standing on a shelf | The collection. They also look like sound bars |
| A record seen from the front | The music itself |
| The stem and the flag on that record | It becomes a musical note: the collection is there to be played |

The shapes are few and thick, so the icon is still clear when it is small. It also has a version in one color, for phones that color all icons the same way.

## Colors

The idea is a city in the evening: a dark violet sky and bright signs. Music is often for the evening, and bright colors on a calm background make the app easy to recognise.

| Color | Value | Used for |
|---|---|---|
| Night violet | `#17102B` | Background in the dark theme. Dark enough for covers of any color to stand out |
| Hot pink | `#FF4F81` | The note in the icon, because playing is the main thing. A slightly lighter tone is used for buttons and the slider |
| Coral and gold | `#FF8A5B`, `#FFD23F` | The records on the shelf. Warm, so the violet does not look cold |
| White | `#FFFFFF` | The shelf in the icon |

The light theme uses the same family: a very light violet as the background and a darker pink for buttons. The app follows the theme of the phone.

All colors are in `Theme.kt`. Text must keep a contrast of at least 4.5 to its background.
