# Reverse Webcam

Record webcam video with audio, pick the Take you like, and watch it backwards, picture and sound. A learning example: a React frontend, a Spring Boot API and short-lived Workers on Kubernetes (Rancher Desktop).

**This is not a production service:**

- **No auth.** Anyone who can reach the API can list, watch, Submit and Stop.
- **No cleanup.** Submitted Takes, Reversed Videos and finished Kubernetes Jobs stay until you delete them (see [Cleaning up](#cleaning-up)).
- **Local-only Worker image.** It is built on your machine and never pulled (`imagePullPolicy: Never`), so it only works on a single-node cluster that shares your Docker images.
- **`hostPath` assumption.** The API runs on your machine and the Workers in the Rancher Desktop VM. They share files through the data directory, which must be one the VM can see, such as a folder under your home. Verified on Linux only.
- **Short Takes only.** The Reversal holds the whole uncompressed video in memory, so a long Take can fail even when it is under the 50 MB limit.

## Architecture

```
Browser (React)  ──/api──▶  API (Spring Boot, on your machine)  ──▶  Kubernetes: one Job per Video
                                      │                                       │
                                      └──────▶  data directory  ◀─────────  Worker (ffmpeg)
```

- You make **Takes** in the browser. Nothing is uploaded until you Submit one.
- A **Submission** uploads that Take and creates a **Video**, identified by an id, with its own folder in the data directory.
- A **Worker**, run as a Kubernetes Job, performs the **Reversal** and writes the **Reversed Video** into that folder.
- The Video's **State** (`PENDING`, `STARTED`, `COMPLETED`, `FAILED`, `CANCELLED`) is worked out from those files and the Job. There is no database.
- A **Job** is a Worker that is still active. You can list Jobs and **Stop** one, which makes its Video `CANCELLED` for good.

The terms are defined in [GLOSSARY.md](GLOSSARY.md); [Runtime flows](#runtime-flows) shows each request step by step.

## Quick start

You need:

- Rancher Desktop with Kubernetes enabled and the `dockerd (moby)` container engine
- `kubectl` with `rancher-desktop` as the current context (`kubectl config use-context rancher-desktop`)
- Java 21
- Node 26 with npm
- A webcam, a microphone and a current browser

Then, from a clean checkout:

```sh
# 1. Build the Worker image (again whenever worker/ changes)
docker build -t reverse-worker:local worker

# 2. Start the API on port 8080 (leave it running)
./gradlew bootRun

# 3. In a second terminal, start the frontend
cd frontend
npm install
npm run dev
```

Open <http://localhost:5173>, record a Take, select it, Submit it and watch it on the Videos page.

## Smoke checklist

Automated tests use a mocked cluster, webcam and API, so check these by hand with everything running:

- [ ] The Record page shows your webcam; record two Takes, play them back and discard one
- [ ] Say something in a Take, select it and Submit: an id and a State appear
- [ ] On the Videos page the State changes to `COMPLETED` without reloading
- [ ] The Reversed Video plays backwards, **with the sound reversed**
- [ ] Record a long Take (about 30 seconds), Submit it and press Stop on the Jobs page: the Job disappears, and the Videos page shows `CANCELLED`
- [ ] `kubectl get jobs,pods -l app=reverse-worker` shows nothing left of the stopped Job

## Cleaning up

This removes every Video. Shut down the API first. Adjust the path if you changed `reverse.data-dir`.

```sh
# remove all jobs with label k:v
kubectl delete jobs -l app=reverse-worker
# remove everything in the path
rm -r ~/reverse-webcam-data
```

## API

| Resource | Method | Path | Success |
|---|---|---|---|
| Video | GET | `/api/videos` | 200, list (optional `?state=`) |
| Video | GET | `/api/videos/{id}` | 200 |
| Video | GET | `/api/videos/{id}/reversed` | 200, `video/webm` |
| Video | POST | `/api/videos` | 201, new video (multipart part `file`) |
| Job | GET | `/api/jobs` | 200, list of active Jobs |
| Job | DELETE | `/api/jobs/{id}` | 204 |

You can test the API flow Manuel like this:
Replace `/path/to/your/take.webm` with a video of your own. \
The API uses your kubeconfig's current context and creates Jobs in its namespace, or `default`.

```sh
curl -F "file=@/path/to/your/take.webm;type=video/webm" localhost:8080/api/videos
curl localhost:8080/api/videos/{id}
curl "localhost:8080/api/videos?state=COMPLETED"
curl -o reversed.webm localhost:8080/api/videos/{id}/reversed
curl localhost:8080/api/jobs
curl -X DELETE localhost:8080/api/jobs/{id}
```

### Errors

| Request | Status | When |
|---|---|---|
| `POST /api/videos` | `400` | The file is empty |
| `POST /api/videos` | `413` | The file is over 50 MB |
| `POST /api/videos` | `415` | The content type is not `video/*` |
| `GET /api/videos/{id}` | `404` | Unknown Video |
| `GET /api/videos/{id}/reversed` | `404` | Unknown Video |
| `GET /api/videos/{id}/reversed` | `409` | The Video is not `COMPLETED` |
| `DELETE /api/jobs/{id}` | `404` | No active Job |

### Video State

The State is worked out on each request. The first match wins:

| Order | State | When |
|---|---|---|
| 1 | `CANCELLED` | The Video was stopped |
| 2 | `COMPLETED` | The Reversed Video exists |
| 3 | `FAILED` or `STARTED` | As the Kubernetes Job reports |
| 4 | `PENDING` | None of the above |

- If a Job without a Reversed Video is removed from the cluster, its Video reads `PENDING` again.
- `GET /api/videos` lists Videos by Submission time, newest first.

### Jobs

- `GET /api/jobs` lists active Jobs only, each with `videoId`, State and `startedAt`.
- Hand-run Jobs without a Video in the data directory are not listed.
- `DELETE /api/jobs/{id}` stops a Job:
  1. Writes a `CANCELLED` file in the Video's folder.
  2. Removes the Kubernetes Job and its pods.

## Env propertiese (backend) 

| Property | Default | Meaning |
|---|---|---|
| `reverse.data-dir` | `~/reverse-webcam-data` | One folder per Video; must be under a directory shared with the VM |
| `reverse.worker-image` | `reverse-worker:local` | Image the Worker runs |

`./gradlew build` runs the tests and needs no cluster.

## Backend layers

The backend has four packages: `presentation`, `application`, `domain` and `infrastructure`. The diagrams use Videos as the example.

### Code flow

Who calls whom while the app runs:

```mermaid
flowchart LR
    C[VideoController<br/><i>presentation</i>] --> S[VideoServiceImpl<br/><i>application</i>]
    S --> R[VideoRepositoryImpl<br/><i>infrastructure</i>]
    S --> K[KubernetesVideoReverser<br/><i>infrastructure</i>]
    S --> V[Video<br/><i>domain</i>]
    R --> D[(Data directory)]
    K --> J[Kubernetes]
```

### Dependency direction

Which layer knows about which in the source code:

```mermaid
%%{init: {'class': {'hideEmptyMembersBox': true}}}%%
classDiagram
    direction TB
    class presentation
    class application
    class domain {
        defines the interfaces
    }
    class infrastructure {
        implements the interfaces
    }
    presentation --> application
    application --> domain
    domain <-- infrastructure
```

All arrows lead towards `domain`, which depends on no other layer.

How the direction is reversed: 

presentation ──▶ application ──▶ domain ◀── infrastructure 

Without an interface:  
application ──uses──▶ infrastructure 

With an interface:
application ──uses──▶ VideoReverser (domain) ◀──implements── infrastructure

## Worker

A Worker performs the Reversal of one Video, picture and sound, and runs as a Kubernetes Job. Its image is built in step 1 of the [Quick start](#quick-start).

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

From the repo root, with any short video that has sound as the Take. This also needs `envsubst`, and `ffplay` (part of ffmpeg) to watch the results:

```sh
# initial setup folder
export DATA_DIR="$HOME/reverse-webcam-data" VIDEO_ID=sample
mkdir -p "$DATA_DIR/$VIDEO_ID"

# copy a video to use as the Take
# (first put a short video with sound at $DATA_DIR/original)
cp "$DATA_DIR/original" "$DATA_DIR/$VIDEO_ID/original"

# update yaml template placeholders and apply it to kubernetes 
envsubst '$DATA_DIR $VIDEO_ID' < worker/job.yaml | kubectl --context rancher-desktop apply -f -

# run the job
kubectl --context rancher-desktop wait --for=condition=complete "job/reverse-$VIDEO_ID" --timeout=120s

# clean up job
kubectl --context rancher-desktop delete job "reverse-$VIDEO_ID"

# watch the original and the Reversed Video
ffplay "$DATA_DIR/$VIDEO_ID/original"
ffplay "$DATA_DIR/$VIDEO_ID/reversed.webm"

```



## Runtime flows

The API and the Worker never call each other. They share the data directory, and the API asks Kubernetes about the Job. \
A solid arrow is a request or action, a dashed arrow its response.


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
