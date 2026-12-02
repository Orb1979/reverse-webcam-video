# Reverse Webcam

A service where a user records webcam video with audio, picks the take they like, and gets back a reversed version to watch.

## Language

**Take**:
One webcam recording (video and audio) made in the browser. A user may make many Takes and discard any of them; only Takes that were never submitted exist solely on the client.
_Avoid_: Clip, attempt, recording

**Submission**:
The act of uploading the one chosen Take for reversal. It creates a Video.
_Avoid_: Upload (as a noun for the entity), request

**Video**:
A submitted Take and everything the service holds about it: the original, its reversal state, and the reversed result. Identified by an id.
_Avoid_: Task, file

**Reversal**:
Producing a Video whose picture and sound play backwards relative to the original.
_Avoid_: Conversion, processing, transcoding

**Reversed Video**:
The result of a Reversal, watched through a link the service returns.
_Avoid_: Output, result file

**Worker**:
The short-lived process that performs one Reversal for one Video, then exits.
_Avoid_: Processor, runner, consumer

**Job**:
A Worker that is currently active (Video in `PENDING` or `STARTED`), identified by its Video's id. Jobs can be listed and stopped.
_Avoid_: Task, process, pod

**State**:
Where a Video is in its Reversal: `PENDING` (submitted, Worker not yet running), `STARTED` (Worker running), `COMPLETED` (Reversed Video available), `FAILED` (Worker ended unsuccessfully), `CANCELLED` (Job was stopped by a person). `COMPLETED`, `FAILED` and `CANCELLED` are terminal.
_Avoid_: Status, phase

**Stop**:
Deliberately ending a Job before it finishes, which moves its Video to `CANCELLED`. A stopped Video is never restarted; the user makes a new Submission.
_Avoid_: Kill, abort, delete
