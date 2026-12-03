FROM alpine:3.22
RUN apk add --no-cache ffmpeg
COPY --chmod=755 reverse.sh /usr/local/bin/reverse
ENTRYPOINT ["/usr/local/bin/reverse"]
