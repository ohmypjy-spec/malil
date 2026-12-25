package kr.malil;
import android.accounts.Account;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.CalendarContract;
import android.provider.CalendarContract.*;
import org.json.*;
import java.util.*;
/** 휴대폰 캘린더(삼성 캘린더가 보여 주는 바로 그 자료)를 읽고 쓴다. */
class Cal {
  static SharedPreferences pref(Context c) { return c.getSharedPreferences("malil", 0); }
  static boolean ok(Context c) { return c.checkSelfPermission("android.permission.READ_CALENDAR") == 0 && c.checkSelfPermission("android.permission.WRITE_CALENDAR") == 0; }
  static long shift(long t, boolean toUtc) {
    Calendar a = Calendar.getInstance(toUtc ? TimeZone.getDefault() : TimeZone.getTimeZone("UTC")), b = Calendar.getInstance(toUtc ? TimeZone.getTimeZone("UTC") : TimeZone.getDefault());
    a.setTimeInMillis(t); b.clear(); b.set(a.get(Calendar.YEAR), a.get(Calendar.MONTH), a.get(Calendar.DATE)); return b.getTimeInMillis();
  }
  static String[] target(Context c, JSONArray out) throws JSONException {
    String want = pref(c).getString("cal", ""); String[] best = null; int score = -1;
    Cursor q = c.getContentResolver().query(Calendars.CONTENT_URI, new String[]{Calendars._ID, Calendars.CALENDAR_DISPLAY_NAME, Calendars.ACCOUNT_NAME, Calendars.ACCOUNT_TYPE, Calendars.OWNER_ACCOUNT, Calendars.VISIBLE}, Calendars.CALENDAR_ACCESS_LEVEL + ">=500", null, null);
    if (q == null) return null;
    try {
      while (q.moveToNext()) {
        String id = q.getString(0), acc = q.getString(2), type = q.getString(3); boolean g = "com.google".equals(type);
        int s = (id.equals(want) ? 100 : 0) + (g ? 10 : 0) + (acc != null && acc.equals(q.getString(4)) ? 5 : 0) + (q.getInt(5) == 1 ? 2 : 0);
        if (s > score) { score = s; best = new String[]{id, acc, type}; }
        if (out != null) out.put(new JSONObject().put("id", id).put("name", q.getString(1) + (g ? " (구글)" : "")));
      }
    } finally { q.close(); }
    if (out != null && best != null) for (int i = 0; i < out.length(); i++) out.getJSONObject(i).put("on", out.getJSONObject(i).getString("id").equals(best[0]));
    return best;
  }
  static JSONArray list(Context c, long a, long b) throws JSONException {
    JSONArray r = new JSONArray();
    Uri.Builder u = Instances.CONTENT_URI.buildUpon(); ContentUris.appendId(u, a - 86400000L); ContentUris.appendId(u, b + 86400000L);
    Cursor q = c.getContentResolver().query(u.build(), new String[]{Instances.EVENT_ID, Instances.TITLE, Instances.EVENT_LOCATION, Instances.DESCRIPTION, Instances.BEGIN, Instances.END, Instances.ALL_DAY, Instances.RRULE, Instances.STATUS}, Calendars.VISIBLE + "=1", null, Instances.BEGIN);
    if (q == null) return r;
    try {
      while (q.moveToNext()) {
        if (!q.isNull(8) && q.getInt(8) == 2) continue;
        boolean all = q.getInt(6) == 1; long s = q.getLong(4), e = q.getLong(5);
        if (all) { s = shift(s, false); e = shift(e, false); }
        if (s >= b || (e <= a && s < a)) continue;
        String t = q.getString(1), d = q.getString(3), l = q.getString(2), rr = q.getString(7);
        r.put(new JSONObject().put("id", q.getString(0)).put("title", t == null || t.isEmpty() ? "(제목 없음)" : t).put("loc", l == null ? "" : l).put("desc", d == null ? "" : d).put("start", s).put("end", e).put("allDay", all).put("rec", rr != null && !rr.isEmpty()));
      }
    } finally { q.close(); }
    return r;
  }
  static void push(Context c, String[] t) {
    if (t == null || !"com.google".equals(t[2])) return;
    try { Bundle b = new Bundle(); b.putBoolean(ContentResolver.SYNC_EXTRAS_MANUAL, true); b.putBoolean(ContentResolver.SYNC_EXTRAS_EXPEDITED, true); ContentResolver.requestSync(new Account(t[1], t[2]), CalendarContract.AUTHORITY, b); } catch (Exception e) { }
  }
  static String add(Context c, JSONObject o) throws JSONException {
    String[] t = target(c, null); if (t == null) return null;
    boolean all = o.getBoolean("allDay"); long s = o.getLong("start"), e = o.getLong("end"); String rr = o.optString("rrule");
    if (all) { s = shift(s, true); e = shift(e, true); }
    ContentValues v = new ContentValues();
    v.put(Events.CALENDAR_ID, t[0]); v.put(Events.TITLE, o.getString("title")); v.put(Events.EVENT_LOCATION, o.optString("loc")); v.put(Events.DESCRIPTION, o.optString("desc"));
    v.put(Events.DTSTART, s); v.put(Events.ALL_DAY, all ? 1 : 0); v.put(Events.EVENT_TIMEZONE, all ? "UTC" : TimeZone.getDefault().getID());
    if (rr.isEmpty()) v.put(Events.DTEND, e); else { v.put(Events.RRULE, rr); v.put(Events.DURATION, all ? "P" + (e - s) / 86400000L + "D" : "P" + (e - s) / 1000 + "S"); }
    int al = o.optInt("alarm", -1); v.put(Events.HAS_ALARM, al >= 0 ? 1 : 0);
    Uri u = c.getContentResolver().insert(Events.CONTENT_URI, v); if (u == null) return null;
    String id = u.getLastPathSegment();
    if (al >= 0) { ContentValues m = new ContentValues(); m.put(Reminders.EVENT_ID, id); m.put(Reminders.MINUTES, al); m.put(Reminders.METHOD, Reminders.METHOD_ALERT); c.getContentResolver().insert(Reminders.CONTENT_URI, m); }
    push(c, t); return id;
  }
  static boolean edit(Context c, String id, long inst, boolean one, boolean del, long s, long e) {
    ContentResolver r = c.getContentResolver(); long n = Long.parseLong(id); Uri u = ContentUris.withAppendedId(Events.CONTENT_URI, n);
    boolean all = false; Cursor q = r.query(u, new String[]{Events.ALL_DAY}, null, null, null);
    if (q != null) { if (q.moveToFirst()) all = q.getInt(0) == 1; q.close(); }
    ContentValues v = new ContentValues(); boolean ok;
    if (all) { inst = shift(inst, true); s = shift(s, true); e = shift(e, true); }
    if (one) {
      v.put(Events.ORIGINAL_INSTANCE_TIME, inst);
      if (del) v.put(Events.STATUS, Events.STATUS_CANCELED); else { v.put(Events.DTSTART, s); v.put(Events.DURATION, all ? "P" + (e - s) / 86400000L + "D" : "P" + (e - s) / 1000 + "S"); }
      ok = r.insert(ContentUris.withAppendedId(Events.CONTENT_EXCEPTION_URI, n), v) != null;
    } else if (del) ok = r.delete(u, null, null) > 0;
    else { v.put(Events.DTSTART, s); v.put(Events.DTEND, e); ok = r.update(u, v, null, null) > 0; }
    try { push(c, target(c, null)); } catch (Exception x) { }
    return ok;
  }
}
