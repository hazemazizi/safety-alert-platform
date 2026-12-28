import { Point } from '../core/models';

/** Asks the browser where the person is. The error message says what to do instead. */
export function currentLocation(): Promise<Point> {
  return new Promise((resolve, reject) => {
    if (!navigator.geolocation) {
      reject(new Error('This browser cannot find your location. Click the map instead.'));
      return;
    }
    navigator.geolocation.getCurrentPosition(
      ({ coords }) => resolve({ lat: coords.latitude, lng: coords.longitude }),
      () => reject(new Error('Your location is not available. Allow it in the browser, or click the map.')),
      { enableHighAccuracy: true, timeout: 10_000 },
    );
  });
}
