import {
  ChangeDetectionStrategy, Component, ElementRef, OnDestroy, afterNextRender, effect, inject, input, output, signal,
} from '@angular/core';
import * as L from 'leaflet';
import { Alert, Point, TUNIS, label } from '../core/models';

/** A Leaflet map with OpenStreetMap tiles. Shows alerts, a search circle or one chosen point. */
@Component({
  selector: 'app-map',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: '',
  host: { role: 'application', 'aria-label': 'Map' },
})
export class AlertMap implements OnDestroy {
  readonly center = input<Point>(TUNIS);
  readonly radiusKm = input<number | null>(null);
  readonly alerts = input<Alert[]>([]);
  readonly picked = input<Point | null>(null);
  readonly selectedId = input<string | null>(null);

  readonly clicked = output<Point>();
  readonly alertSelected = output<string>();

  private readonly element = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;
  private readonly map = signal<L.Map | null>(null);
  private readonly markers = L.layerGroup();
  private readonly area = L.layerGroup();
  private resizes?: ResizeObserver;

  constructor() {
    afterNextRender(() => {
      const map = L.map(this.element).setView(this.center(), 13);
      L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
        maxZoom: 19,
        attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors',
      }).addTo(map);
      map.addLayer(this.area).addLayer(this.markers);
      map.on('click', (event) => this.clicked.emit(toPoint(event.latlng)));
      this.resizes = new ResizeObserver(() => map.invalidateSize());
      this.resizes.observe(this.element);
      this.map.set(map);
    });
    effect(() => this.drawArea());
    effect(() => this.drawMarkers());
  }

  ngOnDestroy() {
    this.resizes?.disconnect();
    this.map()?.remove();
  }

  private drawArea() {
    const map = this.map();
    const center = this.center();
    const radiusKm = this.radiusKm();
    if (!map) {
      return;
    }
    this.area.clearLayers();
    if (radiusKm === null) {
      map.setView(center, Math.max(map.getZoom(), 13));
      return;
    }
    const circle = L.circle(center, { radius: radiusKm * 1000, className: 'search-area', interactive: false });
    this.area.addLayer(circle);
    map.fitBounds(circle.getBounds());
  }

  private drawMarkers() {
    if (!this.map()) {
      return;
    }
    this.markers.clearLayers();
    for (const alert of this.alerts()) {
      const title = `${label(alert.type)}, ${label(alert.severity)}, ${label(alert.status)}`;
      L.marker(alert, {
        title,
        alt: title,
        zIndexOffset: alert.id === this.selectedId() ? 1000 : 0,
        icon: pin(alert.type.charAt(0), alert.severity, alert.id === this.selectedId(), alert.status),
      }).on('click', () => this.alertSelected.emit(alert.id)).addTo(this.markers);
    }
    const picked = this.picked();
    if (picked) {
      L.marker(picked, { title: 'Alert location', alt: 'Alert location', icon: pin('!', 'PICKED', true, 'OPEN') })
        .addTo(this.markers);
    }
  }
}

function pin(letter: string, severity: string, selected: boolean, status: string) {
  const size = selected ? 40 : 32;
  return L.divIcon({
    className: `pin${selected ? ' selected' : ''}`,
    html: `<span data-severity="${severity}" data-status="${status}"><b>${letter}</b></span>`,
    iconSize: [size, size],
    iconAnchor: [size / 2, size * 1.15],
  });
}

function toPoint(position: L.LatLng): Point {
  const { lat, lng } = position.wrap();
  return { lat, lng };
}
