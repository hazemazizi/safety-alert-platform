package com.safetyalert.alerts.alert;

/** An alert only moves forward: OPEN, then ACKNOWLEDGED, then RESOLVED. */
public enum AlertStatus {
    OPEN, ACKNOWLEDGED, RESOLVED
}
