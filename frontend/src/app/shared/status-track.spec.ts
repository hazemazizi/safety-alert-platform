import { TestBed } from '@angular/core/testing';
import { Alert } from '../core/models';
import { StatusTrack } from './status-track';
import { duration } from './time';

describe('StatusTrack', () => {
  it('shows how far the alert is and how long each stop took', async () => {
    const created = Date.now() - 3 * 60 * 60_000;
    const alert: Alert = {
      id: '1', type: 'FIRE', severity: 'HIGH', description: null, status: 'ACKNOWLEDGED', lat: 0, lng: 0,
      createdAt: new Date(created).toISOString(),
      acknowledgedAt: new Date(created + 7 * 60_000).toISOString(), resolvedAt: null,
    };
    const fixture = TestBed.createComponent(StatusTrack);
    fixture.componentRef.setInput('alert', alert);
    await fixture.whenStable();
    const stops = [...fixture.nativeElement.querySelectorAll('li')] as HTMLElement[];
    expect(stops.map((stop) => stop.classList.contains('done'))).toEqual([true, true, false]);
    expect(stops[0].textContent).toContain('3 h ago');
    expect(stops[1].textContent).toContain('after 7 min');
    expect(stops[2].textContent).toContain('not yet');
  });
});

describe('duration', () => {
  it('uses the units people would', () => {
    expect([10, 60, 65, 130, 1500, 3000].map((minutes) => duration(minutes * 60_000)))
      .toEqual(['10 min', '1 h', '1 h 5 min', '2 h 10 min', '1 day', '2 days']);
    expect(duration(5_000)).toBe('less than a minute');
  });
});
