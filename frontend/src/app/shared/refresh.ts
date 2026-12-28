import { Observable, catchError, map, of, switchMap, timer } from 'rxjs';

export type Result<T> = { ok: true; value: T } | { ok: false; error: unknown };

/** Loads now and then every 10 seconds. A failed attempt does not stop the next one. */
export function every10Seconds<T>(load: () => Observable<T>): Observable<Result<T>> {
  return timer(0, 10_000).pipe(
    switchMap(() => load().pipe(
      map((value): Result<T> => ({ ok: true, value })),
      catchError((error: unknown) => of<Result<T>>({ ok: false, error })),
    )),
  );
}
