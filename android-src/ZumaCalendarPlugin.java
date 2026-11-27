package pe.zumaingenieros.agenda;

import android.Manifest;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.PermissionState;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import java.util.TimeZone;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Agenda ZUMA: guarda las actividades en el calendario del teléfono (CalendarContract).
 * Crea, actualiza y borra eventos sin recordatorio propio (la alarma la da la app).
 */
@CapacitorPlugin(
    name = "ZumaCalendar",
    permissions = {
        @Permission(strings = { Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR }, alias = "calendar")
    }
)
public class ZumaCalendarPlugin extends Plugin {

    private boolean granted() {
        return getPermissionState("calendar") == PermissionState.GRANTED;
    }

    @PluginMethod
    public void listCalendars(PluginCall call) {
        if (!granted()) {
            call.reject("Sin permiso de calendario", "NO_PERMISSION");
            return;
        }
        String[] proj = {
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.ACCOUNT_TYPE,
            CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL,
            CalendarContract.Calendars.IS_PRIMARY,
            CalendarContract.Calendars.VISIBLE
        };
        JSArray list = new JSArray();
        try (Cursor c = getContext().getContentResolver().query(CalendarContract.Calendars.CONTENT_URI, proj, null, null, null)) {
            while (c != null && c.moveToNext()) {
                if (c.getInt(4) < CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR) continue;
                JSObject o = new JSObject();
                o.put("id", c.getLong(0));
                o.put("name", c.getString(1));
                o.put("account", c.getString(2));
                o.put("accountType", c.getString(3));
                o.put("primary", !c.isNull(5) && c.getInt(5) == 1);
                o.put("visible", c.getInt(6) == 1);
                list.put(o);
            }
        } catch (Exception e) {
            call.reject("No se pudieron leer los calendarios: " + e.getMessage());
            return;
        }
        JSObject res = new JSObject();
        res.put("calendars", list);
        call.resolve(res);
    }

    @PluginMethod
    public void createLocalCalendar(PluginCall call) {
        if (!granted()) {
            call.reject("Sin permiso de calendario", "NO_PERMISSION");
            return;
        }
        String name = call.getString("name", "Agenda ZUMA");
        Uri uri = CalendarContract.Calendars.CONTENT_URI
            .buildUpon()
            .appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
            .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_NAME, name)
            .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL)
            .build();
        ContentValues v = new ContentValues();
        v.put(CalendarContract.Calendars.ACCOUNT_NAME, name);
        v.put(CalendarContract.Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL);
        v.put(CalendarContract.Calendars.NAME, name);
        v.put(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME, name);
        v.put(CalendarContract.Calendars.CALENDAR_COLOR, 0xFFE3A72F);
        v.put(CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL, CalendarContract.Calendars.CAL_ACCESS_OWNER);
        v.put(CalendarContract.Calendars.OWNER_ACCOUNT, name);
        v.put(CalendarContract.Calendars.VISIBLE, 1);
        v.put(CalendarContract.Calendars.SYNC_EVENTS, 1);
        v.put(CalendarContract.Calendars.CALENDAR_TIME_ZONE, TimeZone.getDefault().getID());
        try {
            Uri created = getContext().getContentResolver().insert(uri, v);
            if (created == null) {
                call.reject("No se pudo crear el calendario");
                return;
            }
            JSObject res = new JSObject();
            res.put("id", ContentUris.parseId(created));
            call.resolve(res);
        } catch (Exception e) {
            call.reject("No se pudo crear el calendario: " + e.getMessage());
        }
    }

    /** Aplica una lista de operaciones: insert, update (o insert si ya no existe) y delete. */
    @PluginMethod
    public void apply(PluginCall call) {
        if (!granted()) {
            call.reject("Sin permiso de calendario", "NO_PERMISSION");
            return;
        }
        JSObject data = call.getData();
        long calendarId = data.optLong("calendarId", -1L);
        JSONArray ops = data.optJSONArray("ops");
        if (ops == null) ops = new JSONArray();
        ContentResolver cr = getContext().getContentResolver();
        String tz = TimeZone.getDefault().getID();
        JSArray results = new JSArray();
        for (int i = 0; i < ops.length(); i++) {
            JSONObject op = ops.optJSONObject(i);
            if (op == null) continue;
            JSObject r = new JSObject();
            r.put("key", op.optString("key"));
            try {
                String kind = op.optString("op");
                long id = op.optLong("id", -1L);
                if ("delete".equals(kind)) {
                    int n = id > 0 ? cr.delete(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, id), null, null) : 0;
                    r.put("ok", true);
                    r.put("n", n);
                } else {
                    boolean allDay = op.optBoolean("allDay", false);
                    ContentValues v = new ContentValues();
                    v.put(CalendarContract.Events.TITLE, op.optString("title", "Actividad"));
                    v.put(CalendarContract.Events.DTSTART, op.optLong("start"));
                    v.put(CalendarContract.Events.DTEND, op.optLong("end"));
                    v.put(CalendarContract.Events.ALL_DAY, allDay ? 1 : 0);
                    v.put(CalendarContract.Events.EVENT_TIMEZONE, allDay ? "UTC" : tz);
                    v.put(CalendarContract.Events.EVENT_LOCATION, op.optString("location", ""));
                    v.put(CalendarContract.Events.DESCRIPTION, op.optString("description", ""));
                    v.put(CalendarContract.Events.HAS_ALARM, 0);
                    boolean done = false;
                    if ("update".equals(kind) && id > 0) {
                        int n = cr.update(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, id), v, null, null);
                        if (n > 0) {
                            r.put("id", id);
                            done = true;
                        }
                    }
                    if (!done) {
                        v.put(CalendarContract.Events.CALENDAR_ID, calendarId);
                        Uri u = cr.insert(CalendarContract.Events.CONTENT_URI, v);
                        r.put("id", u != null ? ContentUris.parseId(u) : -1);
                    }
                    r.put("ok", true);
                }
            } catch (Exception e) {
                r.put("ok", false);
                r.put("error", String.valueOf(e.getMessage()));
            }
            results.put(r);
        }
        JSObject res = new JSObject();
        res.put("results", results);
        call.resolve(res);
    }
}
