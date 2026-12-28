const MINUTE = 60_000;

/** 3 min, 2 h 5 min, 4 days. */
export function duration(milliseconds: number): string {
  const minutes = Math.round(milliseconds / MINUTE);
  if (minutes < 1) {
    return 'less than a minute';
  }
  if (minutes < 60) {
    return `${minutes} min`;
  }
  const hours = Math.floor(minutes / 60);
  if (hours < 24) {
    return minutes % 60 ? `${hours} h ${minutes % 60} min` : `${hours} h`;
  }
  const days = Math.floor(hours / 24);
  return days === 1 ? '1 day' : `${days} days`;
}

export function ago(iso: string, now = Date.now()): string {
  const elapsed = now - Date.parse(iso);
  return elapsed < MINUTE ? 'just now' : `${duration(elapsed)} ago`;
}
