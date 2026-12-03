import { useState } from 'react';

/** One webcam recording. It exists only in the browser unless submitted. */
export interface Take {
  number: number;
  blob: Blob;
  url: string;
}

export function useTakes() {
  const [takes, setTakes] = useState<Take[]>([]);
  const [selected, select] = useState<number | null>(null);
  const [recorded, setRecorded] = useState(0);

  function add(blob: Blob) {
    const take = { number: recorded + 1, blob, url: URL.createObjectURL(blob) };
    setRecorded(take.number);
    setTakes((current) => [...current, take]);
  }

  function discard(take: Take) {
    URL.revokeObjectURL(take.url);
    setTakes((current) => current.filter((other) => other.number !== take.number));
    if (selected === take.number) {
      select(null);
    }
  }

  return { takes, selected: takes.find((take) => take.number === selected), add, discard, select };
}

export type Takes = ReturnType<typeof useTakes>;
