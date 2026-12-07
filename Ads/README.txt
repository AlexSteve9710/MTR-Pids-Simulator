MTR.PIDS advertisement media
============================

Drop advertisement files into this folder. They are copied to the application
output folder on build.

Supported files
- Images: .jpg .jpeg .png .bmp
- Videos: .mp4 .wmv .avi  (playback uses Windows Media Foundation; H.264 MP4 works)

Rotation order
1. All videos are played first, in file-name order, each until it ends.
2. Then all images are shown, in file-name order, for 10 seconds each.
3. The list loops from the beginning.

The rotation can be turned off from the Settings panel ("Show advertisements").
If this folder contains no supported media, the display shows the four-train
board instead of the advertisement panel.

sample-ad.mp4 is a short demo clip (aerial MTR footage), re-encoded to
1600x670 H.264 with the original letterbox bars removed. Replace or delete it
as needed.
