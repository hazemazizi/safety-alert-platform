export type Role = 'CITIZEN' | 'RESPONDER' | 'ADMIN';
export type AlertType = 'FIRE' | 'MEDICAL' | 'ACCIDENT' | 'THREAT' | 'OTHER';
export type Severity = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
export type AlertStatus = 'OPEN' | 'ACKNOWLEDGED' | 'RESOLVED';
export type TriageSource = 'AI' | 'RULES';

export interface Point {
  lat: number;
  lng: number;
}

export interface Alert extends Point {
  id: string;
  type: AlertType;
  severity: Severity;
  description: string | null;
  status: AlertStatus;
  createdAt: string;
  acknowledgedAt: string | null;
  resolvedAt: string | null;
  /** Short facts for responders, from the triage suggestion the citizen used. */
  keyFacts?: string[];
  triageSource?: TriageSource | null;
}

export interface NearbyAlert {
  distanceKm: number;
  alert: Alert;
}

export interface NewAlert extends Point {
  type: AlertType;
  severity: Severity;
  description: string;
  keyFacts?: string[];
  triageSource?: TriageSource;
  suggestedType?: AlertType;
  suggestedSeverity?: Severity;
}

/** A suggestion from the description; the citizen still chooses. */
export interface Triage {
  type: AlertType;
  severity: Severity;
  facts: string[];
  source: TriageSource;
}

export interface User {
  id: string;
  email: string;
  fullName: string;
  phone: string | null;
  role: Role;
  createdAt: string;
}

export interface Page<T> {
  items: T[];
  page: number;
  size: number;
  total: number;
}

export interface Contact {
  id: string;
  name: string;
  phone: string;
  relationship: string | null;
}

export interface Summary {
  total: number;
  byStatus: Record<AlertStatus, number>;
  byType: Record<AlertType, number>;
}

export interface DailyCount {
  date: string;
  count: number;
}

export interface ResponseTime {
  averageMinutes: number | null;
  medianMinutes: number | null;
}

export interface ResponseTimes {
  acknowledge: ResponseTime;
  resolve: ResponseTime;
}

export const TYPES: AlertType[] = ['FIRE', 'MEDICAL', 'ACCIDENT', 'THREAT', 'OTHER'];
export const SEVERITIES: Severity[] = ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'];
export const ROLES: Role[] = ['CITIZEN', 'RESPONDER', 'ADMIN'];
export const TUNIS: Point = { lat: 36.8065, lng: 10.1815 };

/** FIRE becomes Fire. */
export function label(value: string): string {
  return value.charAt(0) + value.slice(1).toLowerCase();
}
