package com.biolab.ticketing.policy;

import com.biolab.ticketing.ws.Permission;

/**
 * The clearance -> permission rules.
 *
 *   READ   : any clearance
 *   WRITE  : clearance >= 2
 *   EXPORT : clearance >= 3
 *
 * Max ticket duration: 5 min (level 1), 15 min (level 2), 30 min (level 3).
 * A longer request is CLAMPED to the maximum (not denied); the response shows the real expiry.
 */

public final class ClearancePolicy {

    private ClearancePolicy() { }

    //with this given clearance -> can i get this type of permission ?
    public static boolean allows(int clearance, Permission permission) {
        return switch (permission) {
            case READ -> true;
            case WRITE -> clearance >= 2;
            case EXPORT -> clearance >= 3;
        };
    }

    public static int maxMinutes(int clearance) {
        if (clearance >= 3) return 30;
        if (clearance == 2) return 15;
        return 5;
    }

    /** Between 1 minute and the maximum allowed for this clearance. */
    public static int clampDuration(int clearance, int requestedMinutes) {
        return Math.max(1, Math.min(requestedMinutes, maxMinutes(clearance)));
    }
}
