package com.cbl.lifemanager;

import android.content.Context;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

final class Ics {
    private Ics() {
    }

    static String export(List<Event> events) {
        StringBuilder out = new StringBuilder();
        out.append("BEGIN:VCALENDAR\r\n");
        out.append("VERSION:2.0\r\n");
        out.append("PRODID:-//CBL Life Manager//Events//EN\r\n");
        out.append("CALSCALE:GREGORIAN\r\n");
        out.append("METHOD:PUBLISH\r\n");

        ArrayList<Event> sorted = new ArrayList<>(events);
        Collections.sort(sorted, new Comparator<Event>() {
            @Override
            public int compare(Event a, Event b) {
                int date = a.date.compareTo(b.date);
                return date != 0 ? date : a.time.compareTo(b.time);
            }
        });

        SimpleDateFormat dayFormat = new SimpleDateFormat("yyyyMMdd", Locale.ENGLISH);
        SimpleDateFormat timeFormat = new SimpleDateFormat("yyyyMMdd'T'HHmmss", Locale.ENGLISH);
        SimpleDateFormat utcFormat = new SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.ENGLISH);
        utcFormat.setTimeZone(TimeZone.getTimeZone("UTC"));
        String stamp = utcFormat.format(new Date());

        for (Event event : sorted) {
            Date day = parseDate(event.date);
            if (day == null) {
                continue;
            }
            int[] hourMinute = parseHourMinute(event.time);
            boolean timed = hourMinute != null;
            Calendar start = Calendar.getInstance();
            start.setTime(day);
            int hour = timed ? hourMinute[0] : 9;
            int minute = timed ? hourMinute[1] : 0;
            start.set(Calendar.HOUR_OF_DAY, hour);
            start.set(Calendar.MINUTE, minute);
            start.set(Calendar.SECOND, 0);
            start.set(Calendar.MILLISECOND, 0);

            Calendar end = (Calendar) start.clone();
            if (timed) {
                end.add(Calendar.HOUR_OF_DAY, 1);
            } else {
                end.add(Calendar.DAY_OF_MONTH, 1);
            }

            out.append("BEGIN:VEVENT\r\n");
            out.append("UID:").append(escape(event.id)).append("@cbl.lifemanager\r\n");
            out.append("DTSTAMP:").append(stamp).append("\r\n");
            if (timed) {
                out.append("DTSTART:").append(timeFormat.format(start.getTime())).append("\r\n");
                out.append("DTEND:").append(timeFormat.format(end.getTime())).append("\r\n");
            } else {
                out.append("DTSTART;VALUE=DATE:")
                        .append(dayFormat.format(start.getTime())).append("\r\n");
                out.append("DTEND;VALUE=DATE:")
                        .append(dayFormat.format(end.getTime())).append("\r\n");
            }
            out.append("SUMMARY:").append(escape(event.title)).append("\r\n");
            String rrule = rruleFor(event);
            if (!rrule.isEmpty()) {
                out.append("RRULE:").append(rrule).append("\r\n");
            }

            String description = descriptionFor(event);
            if (!description.isEmpty()) {
                out.append("DESCRIPTION:").append(escape(description)).append("\r\n");
            }
            if (event.reminderAt > 0) {
                out.append("BEGIN:VALARM\r\n");
                out.append("ACTION:DISPLAY\r\n");
                out.append("DESCRIPTION:").append(escape(event.title)).append("\r\n");
                out.append("TRIGGER;VALUE=DATE-TIME:")
                        .append(utcFormat.format(new Date(event.reminderAt))).append("\r\n");
                out.append("END:VALARM\r\n");
            }
            out.append("END:VEVENT\r\n");
        }
        out.append("END:VCALENDAR\r\n");
        return out.toString();
    }

    static int importInto(Context context, String text) {
        ArrayList<Event> imported = parse(text);
        if (imported.isEmpty()) {
            return 0;
        }
        ArrayList<Event> existing = Store.loadEvents(context);
        int added = 0;
        for (Event candidate : imported) {
            if (!contains(existing, candidate)) {
                existing.add(candidate);
                added++;
            }
        }
        if (added > 0) {
            Snapshots.beforeBulkChange(context);
            Store.saveEvents(context, existing);
        }
        return added;
    }

    static ArrayList<Event> parse(String text) {
        ArrayList<Event> events = new ArrayList<>();
        String normalized = text.replace("\r\n", "\n").replace('\r', '\n');
        String[] rawLines = normalized.split("\n", -1);
        ArrayList<String> lines = new ArrayList<>();
        for (String line : rawLines) {
            if ((line.startsWith(" ") || line.startsWith("\t")) && !lines.isEmpty()) {
                int last = lines.size() - 1;
                lines.set(last, lines.get(last) + line.substring(1));
            } else {
                lines.add(line);
            }
        }

        boolean inEvent = false;
        String summary = "";
        String description = "";
        String start = "";
        String repeat = Task.REPEAT_NONE;
        for (String line : lines) {
            String upper = line.trim().toUpperCase(Locale.ENGLISH);
            if (upper.equals("BEGIN:VEVENT")) {
                inEvent = true;
                summary = "";
                description = "";
                start = "";
                repeat = Task.REPEAT_NONE;
                continue;
            }
            if (upper.equals("END:VEVENT")) {
                if (inEvent) {
                    Event event = build(summary, description, start, repeat);
                    if (event != null) {
                        events.add(event);
                    }
                }
                inEvent = false;
                continue;
            }
            if (!inEvent) {
                continue;
            }
            int colon = line.indexOf(':');
            if (colon < 0) {
                continue;
            }
            String head = line.substring(0, colon);
            int semi = head.indexOf(';');
            if (semi >= 0) {
                head = head.substring(0, semi);
            }
            String name = head.trim().toUpperCase(Locale.ENGLISH);
            String value = line.substring(colon + 1);
            if (name.equals("SUMMARY")) {
                summary = unescape(value).trim();
            } else if (name.equals("DESCRIPTION")) {
                description = unescape(value).trim();
            } else if (name.equals("DTSTART")) {
                start = value.trim();
            } else if (name.equals("RRULE")) {
                repeat = repeatFrom(value);
            }
        }
        return events;
    }

    private static Event build(String summary, String description, String start, String repeat) {
        String raw = start == null ? "" : start.trim();
        if (raw.isEmpty()) {
            return null;
        }
        boolean utc = raw.endsWith("Z") || raw.endsWith("z");
        String clean = utc ? raw.substring(0, raw.length() - 1) : raw;
        clean = clean.replace("-", "").replace(":", "");
        boolean allDay = clean.length() == 8;
        boolean timed = clean.length() >= 15 && clean.charAt(8) == 'T';
        if (!allDay && !timed) {
            return null;
        }
        if (timed) {
            clean = clean.substring(0, 15);
        }
        SimpleDateFormat parser = new SimpleDateFormat(
                allDay ? "yyyyMMdd" : "yyyyMMdd'T'HHmmss", Locale.ENGLISH);
        parser.setLenient(false);
        if (utc) {
            parser.setTimeZone(TimeZone.getTimeZone("UTC"));
        }
        Date parsed;
        try {
            parsed = parser.parse(clean);
        } catch (Exception e) {
            return null;
        }
        Calendar local = Calendar.getInstance();
        local.setTime(parsed);
        String dateKey = Dates.key(local.getTime());
        String time = timed
                ? new SimpleDateFormat("h:mm a", Locale.ENGLISH).format(local.getTime()) : "";
        String title = summary == null ? "" : summary.trim();
        if (title.isEmpty()) {
            title = "Imported event";
        }
        Event event = new Event(Store.newId(), title, dateKey, time);
        event.repeat = Event.safeRepeat(repeat);
        if (description != null && !description.trim().isEmpty()) {
            event.notes = description.trim();
        }
        return event;
    }

    /** Only the four frequencies this app can show; anything else imports as no repeat. */
    private static String repeatFrom(String rrule) {
        String upper = rrule == null ? "" : rrule.toUpperCase(Locale.ENGLISH);
        if (upper.contains("FREQ=DAILY")) {
            return Task.REPEAT_DAILY;
        }
        if (upper.contains("FREQ=WEEKLY")) {
            return Task.REPEAT_WEEKLY;
        }
        if (upper.contains("FREQ=MONTHLY")) {
            return Task.REPEAT_MONTHLY;
        }
        if (upper.contains("FREQ=YEARLY")) {
            return Task.REPEAT_YEARLY;
        }
        return Task.REPEAT_NONE;
    }

    private static String descriptionFor(Event event) {
        StringBuilder text = new StringBuilder();
        if (event.notes != null && !event.notes.trim().isEmpty()) {
            text.append(event.notes.trim());
        }
        if (event.rule != null && event.rule.enabled) {
            if (text.length() > 0) {
                text.append("\n");
            }
            text.append("Alert rule: ").append(event.rule.summary());
        }
        int attachments = event.attachments == null ? 0 : event.attachments.size();
        if (attachments > 0) {
            if (text.length() > 0) {
                text.append("\n");
            }
            text.append("Attachments in CBL Life Manager: ").append(attachments);
        }
        return text.toString();
    }

    private static boolean contains(ArrayList<Event> events, Event candidate) {
        for (Event event : events) {
            if (event.date != null && event.date.equals(candidate.date)
                    && event.time != null && event.time.equals(candidate.time)
                    && event.title != null
                    && event.title.equalsIgnoreCase(candidate.title)) {
                return true;
            }
        }
        return false;
    }

    private static Date parseDate(String value) {
        if (value == null || value.length() != 10) {
            return null;
        }
        try {
            SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH);
            format.setLenient(false);
            return format.parse(value);
        } catch (Exception e) {
            return null;
        }
    }

    private static int[] parseHourMinute(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        String text = value.trim();
        try {
            SimpleDateFormat ampm = new SimpleDateFormat("h:mm a", Locale.ENGLISH);
            ampm.setLenient(false);
            Calendar calendar = Calendar.getInstance();
            calendar.setTime(ampm.parse(text));
            return new int[]{calendar.get(Calendar.HOUR_OF_DAY),
                    calendar.get(Calendar.MINUTE)};
        } catch (Exception failure) {
            Warn.log("Ics.parseHourMinute", failure);
        }
        String[] parts = text.split(":");
        if (parts.length < 2) {
            return null;
        }
        try {
            int hour = Integer.parseInt(parts[0].trim());
            int minute = Integer.parseInt(parts[1].trim());
            if (hour < 0 || hour > 23 || minute < 0 || minute > 59) {
                return null;
            }
            return new int[]{hour, minute};
        } catch (Exception e) {
            return null;
        }
    }

    /** Other calendars read this to repeat the event; the anchor date carries the weekday. */
    private static String rruleFor(Event event) {
        if (Task.REPEAT_DAILY.equals(event.repeat)) {
            return "FREQ=DAILY";
        }
        if (Task.REPEAT_WEEKLY.equals(event.repeat)) {
            return "FREQ=WEEKLY";
        }
        if (Task.REPEAT_MONTHLY.equals(event.repeat)) {
            return "FREQ=MONTHLY";
        }
        if (Task.REPEAT_YEARLY.equals(event.repeat)) {
            return "FREQ=YEARLY";
        }
        return "";
    }

    private static String escape(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '\\':
                    out.append("\\\\");
                    break;
                case ';':
                    out.append("\\;");
                    break;
                case ',':
                    out.append("\\,");
                    break;
                case '\n':
                    out.append("\\n");
                    break;
                case '\r':
                    break;
                default:
                    out.append(c);
            }
        }
        return out.toString();
    }

    private static String unescape(String value) {
        StringBuilder out = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\\' && i + 1 < value.length()) {
                char next = value.charAt(++i);
                if (next == 'n' || next == 'N') {
                    out.append('\n');
                } else {
                    out.append(next);
                }
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }
}
