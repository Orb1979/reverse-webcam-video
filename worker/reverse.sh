#!/bin/sh
set -eu

video_dir="/data/${VIDEO_ID:?VIDEO_ID is required}"
partial="$video_dir/reversed.partial.webm"

ffmpeg -nostdin -y -i "$video_dir/original" \
  -vf reverse -af areverse \
  -c:v libvpx -b:v 1M -c:a libopus \
  "$partial" &
ffmpeg_pid=$!

# This shell is PID 1, which ignores SIGTERM unless it traps it: without this a Stop lets ffmpeg run on.
trap 'kill "$ffmpeg_pid"; exit 143' TERM
wait "$ffmpeg_pid"

# The Reversed Video's existence means COMPLETED, so it must appear only when whole.
mv "$partial" "$video_dir/reversed.webm"
