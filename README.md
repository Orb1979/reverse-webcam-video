# Reverse Webcam

## API

Needs Java 21, the Worker image (below) and a kubeconfig whose current context is `rancher-desktop`. Jobs are created in that context's namespace, or `default`.

```sh
./gradlew bootRun
curl -F "file=@./samples/take.webm;type=video/webm" localhost:8080/api/videos
curl localhost:8080/api/videos/{id}
curl "localhost:8080/api/videos?state=COMPLETED"
curl -o reversed.webm localhost:8080/api/videos/{id}/reversed
curl localhost:8080/api/jobs
curl -X DELETE localhost:8080/api/jobs/{id}
```

| Property | Default | Meaning |
|---|---|---|
| `reverse.data-dir` | `~/reverse-webcam-data` | One folder per Video; must be under a directory shared with the VM |
| `reverse.worker-image` | `reverse-worker:local` | Image the Worker runs |

A Submission over 50 MB gets `413`, a file whose content type is not `video/*` gets `415`, an empty one `400`.

The State is derived on each request: `CANCELLED` once the Video was stopped, otherwise `COMPLETED` once the Reversed Video exists, otherwise `FAILED` or `STARTED` as the Kubernetes Job reports, otherwise `PENDING`. So if a Job without a Reversed Video is removed from the cluster, its Video reads `PENDING` again. The list is ordered by Submission time, newest first. `/reversed` gets `404` for an unknown Video and `409` unless `COMPLETED`.

`/api/jobs` lists active Jobs only (`videoId`, State, `startedAt`). `DELETE /api/jobs/{id}` stops one: it writes a `CANCELLED` file in the Video's folder, then removes the Kubernetes Job and its pods (`204`). It answers `404` if there is no active Job. Hand-run Jobs without a Video in the data directory are not listed. `./gradlew build` runs the tests and needs no cluster.

## Frontend

Needs Node 26 and the API running on port 8080.

```sh
cd frontend
npm install
npm run dev
```

Open <http://localhost:5173>. The dev server passes `/api` on to the API. Browsers allow the camera only on `localhost` or HTTPS. Takes are held in the page's memory until you submit one, so reloading discards them. The Videos view lists every Video, refreshes while any is unfinished and plays Reversed Videos. The Jobs view lists active Jobs every 2 seconds and can Stop each one.

`npm test` runs the page tests against a mocked API; `npm run build` type-checks and builds.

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

A Worker that fails or is stopped leaves no `reversed.webm`; it may leave `reversed.partial.webm`.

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



## Runtime flows

The API and the Worker never call each other. They share the data directory, and the API asks Kubernetes about the Job. A solid arrow is a request or action, a dashed arrow its response.

| Colour | Meaning |
|---|---|
| Blue box | parts running on your machine (API, data directory) |
| Orange box | parts inside Rancher Desktop (Kubernetes, Worker) |
| Amber dotted lines | `alt` blocks: only one of the branches happens |
| Red band | errors in the Submission diagram |
| Orange band | the Worker's run |
| Blue, green and orange bands | in the second and third diagrams, one per request |

### Submission and Reversal

```mermaid
%%{init: {'themeVariables': {'labelBoxBorderColor': '#d97706', 'labelBoxBkgColor': '#fde68a', 'labelTextColor': '#000000'}, 'themeCSS': '.loopLine { stroke-dasharray: 2, 6 !important; }'}}%%
sequenceDiagram
    actor User
    box rgba(59,130,246,0.15) Your machine
        participant API
        participant Data as Data directory
    end
    box rgba(245,158,11,0.15) Rancher Desktop
        participant K8s as Kubernetes
        participant Worker
    end

    User->>API: POST /api/videos (Take)
    alt too large, not a video, or empty
        rect rgba(239,68,68,0.15)
            API-->>User: 413, 415 or 400
        end
    else accepted
        API->>Data: save {id}/original
        Data-->>API: saved
        API->>K8s: create Job reverse-{id}
        alt Job cannot be created
            rect rgba(239,68,68,0.15)
                K8s-->>API: error
                API->>Data: delete {id}
                Data-->>API: deleted
                API-->>User: 500
            end
        else Job created
            K8s-->>API: Job created
            API->>K8s: read Job status
            K8s-->>API: Job status
            API-->>User: 201 with id and State
            rect rgba(245,158,11,0.15)
                K8s->>Worker: run pod
                Worker->>Data: read {id}/original
                Data-->>Worker: original
                Worker->>Data: write {id}/reversed.partial.webm
                alt ffmpeg succeeds
                    Worker->>Data: rename to {id}/reversed.webm
                else ffmpeg fails
                    Worker-->>K8s: exit with error, Job is marked Failed
                end
            end
        end
    end
```

### Following and watching a Video

```mermaid
%%{init: {'themeVariables': {'labelBoxBorderColor': '#d97706', 'labelBoxBkgColor': '#fde68a', 'labelTextColor': '#000000'}, 'themeCSS': '.loopLine { stroke-dasharray: 2, 6 !important; }'}}%%
sequenceDiagram
    actor User
    box rgba(59,130,246,0.15) Your machine
        participant API
        participant Data as Data directory
    end
    box rgba(245,158,11,0.15) Rancher Desktop
        participant K8s as Kubernetes
    end

    rect rgba(59,130,246,0.15)
        User->>API: GET /api/videos/{id}
        API->>Data: look for {id}/original and {id}/reversed.webm
        Data-->>API: which files exist
        alt no original
            API-->>User: 404
        else CANCELLED file exists
            API-->>User: CANCELLED
        else reversed.webm exists
            API-->>User: COMPLETED with reversedUrl
        else no reversed.webm
            API->>K8s: read Job reverse-{id}
            K8s-->>API: Job status
            API-->>User: PENDING, STARTED or FAILED
        end
    end

    rect rgba(34,197,94,0.15)
        User->>API: GET /api/videos (optional ?state=)
        API->>Data: scan Video folders, newest Submission first
        Data-->>API: Videos and their files
        API->>K8s: read the Job of each unfinished Video
        K8s-->>API: Job statuses
        API-->>User: list of Videos
    end

    rect rgba(245,158,11,0.15)
        User->>API: GET /api/videos/{id}/reversed
        API->>Data: look for {id}/original and {id}/reversed.webm
        Data-->>API: which files exist
        alt no original
            API-->>User: 404
        else CANCELLED or no reversed.webm
            API-->>User: 409
        else COMPLETED
            API->>Data: read {id}/reversed.webm
            Data-->>API: file contents
            API-->>User: video/webm stream
        end
    end
```

### Listing and stopping Jobs

```mermaid
%%{init: {'themeVariables': {'labelBoxBorderColor': '#d97706', 'labelBoxBkgColor': '#fde68a', 'labelTextColor': '#000000'}, 'themeCSS': '.loopLine { stroke-dasharray: 2, 6 !important; }'}}%%
sequenceDiagram
    actor Operator
    box rgba(59,130,246,0.15) Your machine
        participant API
        participant Data as Data directory
    end
    box rgba(245,158,11,0.15) Rancher Desktop
        participant K8s as Kubernetes
    end

    rect rgba(59,130,246,0.15)
        Operator->>API: GET /api/jobs
        API->>K8s: list Jobs labelled app=reverse-worker
        K8s-->>API: Jobs
        API->>Data: look up the Video of each Job
        Data-->>API: Video files
        Note over API: drop Jobs whose Video is finished or unknown
        API-->>Operator: active Jobs
    end

    rect rgba(34,197,94,0.15)
        Operator->>API: DELETE /api/jobs/{id}
        API->>K8s: list Jobs labelled app=reverse-worker
        K8s-->>API: Jobs
        API->>Data: look up the Video of each Job
        Data-->>API: Video files
        alt no active Job
            API-->>Operator: 404
        else active Job
            API->>Data: write {id}/CANCELLED
            Data-->>API: written
            API->>K8s: delete Job reverse-{id} and its pods
            K8s-->>API: deleted
            API-->>Operator: 204
        end
    end
```
