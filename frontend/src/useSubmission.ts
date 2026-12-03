import { useState } from 'react';
import { ApiError, submitTake, type Video } from './api';
import type { Take } from './useTakes';

export function useSubmission() {
  const [submitting, setSubmitting] = useState(false);
  const [submitted, setSubmitted] = useState<{ take: number; video: Video } | null>(null);
  const [error, setError] = useState<string | null>(null);

  async function submit(take: Take) {
    setSubmitting(true);
    setSubmitted(null);
    setError(null);
    try {
      setSubmitted({ take: take.number, video: await submitTake(take.blob) });
    } catch (cause) {
      setError(cause instanceof ApiError ? cause.message : 'The Take could not be submitted.');
    } finally {
      setSubmitting(false);
    }
  }

  return { submitting, submitted, error, submit };
}

export type Submission = ReturnType<typeof useSubmission>;
