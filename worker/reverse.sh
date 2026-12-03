#!/bin/sh
set -eu

video_dir="/data/${VIDEO_ID:?VIDEO_ID is required}"
partial="$video_dir/reversed.partial.webm"

ffmpeg -nostdin -y -i "$video_dir/original" \
  -vf reverse -af areverse \
  -c:v libvpx -b:v 1M -c:a libopus \
  "$partial"

# The Reversed Video's existence means COMPLETED, so it must appear only when whole.
mv "$partial" "$video_dir/reversed.webm"
