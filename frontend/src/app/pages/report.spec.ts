import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Component, input, output } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { vi } from 'vitest';
import { Point, SEVERITIES, TYPES } from '../core/models';
import { AlertMap } from '../shared/map';
import { Report } from './report';

/** Leaflet needs a real browser; the map isn't what these tests check. */
@Component({ selector: 'app-map', template: '' })
class NoMap {
  readonly center = input<Point>();
  readonly picked = input<Point | null>(null);
  readonly clicked = output<Point>();
}

describe('Report', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    vi.useFakeTimers();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    TestBed.overrideComponent(Report, { remove: { imports: [AlertMap] }, add: { imports: [NoMap] } });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  async function typeDescription(fixture: ReturnType<typeof TestBed.createComponent<Report>>, text: string) {
    const area = fixture.nativeElement.querySelector('textarea') as HTMLTextAreaElement;
    area.value = text;
    area.dispatchEvent(new Event('input'));
    vi.advanceTimersByTime(Report.PAUSE_MS);
    http.expectOne('/api/alerts/triage').flush({
      type: 'FIRE', severity: 'CRITICAL', facts: ['1 person trapped'], source: 'AI',
    });
    fixture.detectChanges();
    await fixture.whenStable();
  }

  function checked(fixture: ReturnType<typeof TestBed.createComponent<Report>>, name: string) {
    const options = name === 'type' ? TYPES : SEVERITIES;
    const inputs = [...fixture.nativeElement.querySelectorAll(`input[name=${name}]`)] as HTMLInputElement[];
    return options[inputs.findIndex((input) => input.checked)];
  }

  it('pre-selects the suggested type and severity and shows the key facts', async () => {
    const fixture = TestBed.createComponent(Report);
    fixture.detectChanges();
    await fixture.whenStable();
    await typeDescription(fixture, 'Smoke from the 3rd floor, someone is trapped');

    expect(checked(fixture, 'type')).toBe('FIRE');
    expect(checked(fixture, 'severity')).toBe('CRITICAL');
    expect(fixture.nativeElement.querySelectorAll('.suggested').length).toBe(2);
    expect(fixture.nativeElement.querySelector('.facts').textContent).toContain('1 person trapped');
  });

  it('keeps a type picked by hand', async () => {
    const fixture = TestBed.createComponent(Report);
    fixture.detectChanges();
    await fixture.whenStable();
    const medical = fixture.nativeElement.querySelectorAll('input[name=type]')[TYPES.indexOf('MEDICAL')] as HTMLInputElement;
    medical.click();
    fixture.detectChanges();
    await typeDescription(fixture, 'Smoke from the 3rd floor, someone is trapped');

    expect(checked(fixture, 'type')).toBe('MEDICAL');
    expect(checked(fixture, 'severity')).toBe('CRITICAL');
    expect(fixture.nativeElement.querySelectorAll('.suggested').length).toBe(1);
  });

  it('drops the suggestion when the description is cleared, but not a choice made by hand', async () => {
    const fixture = TestBed.createComponent(Report);
    fixture.detectChanges();
    await fixture.whenStable();
    await typeDescription(fixture, 'Smoke from the 3rd floor, someone is trapped');
    (fixture.nativeElement.querySelectorAll('input[name=severity]')[SEVERITIES.indexOf('HIGH')] as HTMLInputElement).click();

    const area = fixture.nativeElement.querySelector('textarea') as HTMLTextAreaElement;
    area.value = '';
    area.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    await fixture.whenStable();
    expect(checked(fixture, 'type')).toBeUndefined();
    expect(checked(fixture, 'severity')).toBe('HIGH');
    expect(fixture.nativeElement.querySelector('.facts')).toBeNull();
  });

  it('asks nothing for a short description', () => {
    const fixture = TestBed.createComponent(Report);
    fixture.detectChanges();
    const area = fixture.nativeElement.querySelector('textarea') as HTMLTextAreaElement;
    area.value = 'Fire!';
    area.dispatchEvent(new Event('input'));
    vi.advanceTimersByTime(Report.PAUSE_MS * 2);
    http.expectNone('/api/alerts/triage');
  });
});
