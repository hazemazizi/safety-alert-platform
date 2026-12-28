import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import {
  Alert, AlertStatus, Contact, DailyCount, NearbyAlert, NewAlert, Page, Point, ResponseTimes, Role, Summary, Triage, User,
} from './models';

/** Every call to the gateway, except signing in (see Auth). */
@Injectable({ providedIn: 'root' })
export class Api {
  private readonly http = inject(HttpClient);

  report(alert: NewAlert) {
    return this.http.post<Alert>('/api/alerts', alert);
  }

  triage(description: string) {
    return this.http.post<Triage>('/api/alerts/triage', { description });
  }

  myAlerts() {
    return this.http.get<Alert[]>('/api/alerts/mine');
  }

  nearby(center: Point, radiusKm: number, status: AlertStatus) {
    return this.http.get<NearbyAlert[]>('/api/alerts/nearby', {
      params: { lat: center.lat, lng: center.lng, radiusKm, status },
    });
  }

  acknowledge(id: string) {
    return this.http.post<Alert>(`/api/alerts/${id}/acknowledge`, null);
  }

  resolve(id: string) {
    return this.http.post<Alert>(`/api/alerts/${id}/resolve`, null);
  }

  contacts() {
    return this.http.get<Contact[]>('/api/users/me/contacts');
  }

  addContact(contact: { name: string; phone: string; relationship: string }) {
    return this.http.post<Contact>('/api/users/me/contacts', contact);
  }

  deleteContact(id: string) {
    return this.http.delete<void>(`/api/users/me/contacts/${id}`);
  }

  users(page: number) {
    return this.http.get<Page<User>>('/api/users', { params: { page, size: 20 } });
  }

  changeRole(id: string, role: Role) {
    return this.http.put<User>(`/api/users/${id}/role`, { role });
  }

  summary() {
    return this.http.get<Summary>('/api/analytics/summary');
  }

  trend() {
    return this.http.get<DailyCount[]>('/api/analytics/trend', { params: { days: 14 } });
  }

  responseTimes() {
    return this.http.get<ResponseTimes>('/api/analytics/response-times');
  }
}
