# Reverse Webcam

## Worker

A Worker performs the Reversal of one Video, picture and sound, and runs as a Kubernetes Job. Build its image with Rancher Desktop using the `dockerd (moby)` container engine, so the cluster sees it without a registry:

```sh
docker build -t reverse-worker:local worker
```

### Kubernetes Job contract

| Item | Value |
|---|---|
| Image | `reverse-worker:local`, `imagePullPolicy: Never` |
| Job name | `reverse-{id}` |
| Label | `app=reverse-worker` (Job and pod) |
| Environment variable | `VIDEO_ID` |
| Data directory | `hostPath` volume mounted at `/data` |
| Original | `/data/{id}/original` (no extension; any format ffmpeg reads) |
| Reversed Video | `/data/{id}/reversed.webm` (VP8 + Opus), present only once complete |
| Retries | none: `backoffLimit: 0`, `restartPolicy: Never` |

A Worker that fails leaves no `reversed.webm`; it may leave `reversed.partial.webm`.

### Shared data directory

Rancher Desktop runs in a VM, so `hostPath` refers to the VM's filesystem. A data directory under your home directory is shared with the VM and visible in the pod in both directions (verified on Linux), so no persistent volume is needed.

### Run a Worker by hand

From the repo root, with any short video that has sound as the Take:

```sh
# initial setup folder
export DATA_DIR="$HOME/reverse-webcam-data" VIDEO_ID=sample
mkdir -p "$DATA_DIR/$VIDEO_ID"

# copy some video, which will be used as the input
cp "$DATA_DIR/original" "$DATA_DIR/$VIDEO_ID/original"

# update yaml template placeholders and apply it to kubernetes 
envsubst '$DATA_DIR $VIDEO_ID' < worker/job.yaml | kubectl --context rancher-desktop apply -f -

# run the job
kubectl --context rancher-desktop wait --for=condition=complete "job/reverse-$VIDEO_ID" --timeout=120s

# clean up job
kubectl --context rancher-desktop delete job "reverse-$VIDEO_ID"

# check orignal and reversed movies
ffplay "$DATA_DIR/$VIDEO_ID/original"
ffplay "$DATA_DIR/$VIDEO_ID/reversed.webm"

```


