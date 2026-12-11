package com.loga.sms.sdk.model.v2;

import com.loga.sms.sdk.model.SmsPriority;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * @author Sékou Sallah Sow <sowsekou@hotmail.com>
 */
public final class Account {

    private String clientId;
    private String applicationName;
    private String billing;
    private Set<String> scopes;
    private Set<String> allowedPriorities;
    private RateLimits rateLimits;
    private Usage usage;

    public String getClientId() {
        return clientId;
    }

    public String getApplicationName() {
        return applicationName;
    }

    public String getBilling() {
        return billing;
    }

    public Set<String> getScopes() {
        return scopes == null ? Collections.<String>emptySet() : Collections.unmodifiableSet(scopes);
    }

    public Set<SmsPriority> getAllowedPriorities() {
        Set<SmsPriority> priorities = EnumSet.noneOf(SmsPriority.class);
        if (allowedPriorities != null) {
            for (String value : allowedPriorities) {
                for (SmsPriority priority : SmsPriority.values()) {
                    if (priority.name().equalsIgnoreCase(value)) {
                        priorities.add(priority);
                    }
                }
            }
        }
        return Collections.unmodifiableSet(priorities);
    }

    public boolean allowsPriority(SmsPriority priority) {
        if (priority == null) {
            return false;
        }
        SmsPriority normalized = priority == SmsPriority.QUEUED ? SmsPriority.CAMPAIGN : priority;
        return getAllowedPriorities().contains(normalized);
    }

    public RateLimits getRateLimits() {
        return rateLimits;
    }

    public Usage getUsage() {
        return usage;
    }

    public static final class RateLimits {

        public static final long UNLIMITED = -1L;

        private long perMinute;
        private long perHour;
        private long perDay;

        public long getPerMinute() {
            return perMinute;
        }

        public long getPerHour() {
            return perHour;
        }

        public long getPerDay() {
            return perDay;
        }
    }

    public static final class Usage {

        private long minute;
        private long hour;
        private long day;

        public long getMinute() {
            return minute;
        }

        public long getHour() {
            return hour;
        }

        public long getDay() {
            return day;
        }
    }
}
