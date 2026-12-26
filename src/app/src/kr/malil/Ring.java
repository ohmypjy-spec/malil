package kr.malil;
import android.app.*;
import android.app.job.JobScheduler;
import android.content.*;
import android.media.AudioAttributes;
import android.net.Uri;
import android.os.Build;
import android.provider.*;
import org.json.*;
/** 시계 앱에 넣을 수 없는 알람(일주일 넘게 남았거나 매달 반복)만 직접 울린다. 캘린더 일정으로는 알람을 울리지 않는다. */
class Ring {
  static final int NID = 7;
  static PendingIntent fire(Context c, int code, String title, long at) {
    return PendingIntent.getBroadcast(c, code, new Intent(c, AlarmReceiver.class).setAction("ring" + code).putExtra("title", title).putExtra("at", at), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
  }
  static void set(Context c, int code, String title, long at) {
    AlarmManager m = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
    PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
    try { m.setAlarmClock(new AlarmManager.AlarmClockInfo(at, open), fire(c, code, title, at)); }
    catch (SecurityException e) { m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire(c, code, title, at)); }
  }
  static synchronized void plan(Context c) {
    try {
      long now = System.currentTimeMillis(), last = Math.max(now, Cal.pref(c).getLong("fired", 0)), best = Long.MAX_VALUE; String title = "";
      if (last > now + 120000) last = now;
      JSONArray l = new JSONArray(Cal.pref(c).getString("alarms", "[]"));
      for (int i = 0; i < l.length(); i++) {
        JSONObject e = l.getJSONObject(i); if (e.optBoolean("clock")) continue; long at = e.getLong("at"); JSONObject rec = e.optJSONObject("rec");
        if (rec != null) at = next(rec, at, last); if (at <= last || at > best) continue;
        title = at == best ? title + "\n" + e.getString("title") : e.getString("title"); best = at;
      }
      if (best == Long.MAX_VALUE) ((AlarmManager) c.getSystemService(Context.ALARM_SERVICE)).cancel(fire(c, 1, "", 0)); else set(c, 1, title, best);
    } catch (Exception e) { android.util.Log.e("malil", "plan", e); }
    ((JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE)).cancelAll(); // 예전 판이 걸어 둔 캘린더 감시를 없앤다
  }
  /** 반복 알람이 after 뒤에 처음 울릴 시각 */
  static long next(JSONObject rec, long at, long after) throws JSONException {
    java.util.Calendar t = java.util.Calendar.getInstance(), k = java.util.Calendar.getInstance(); t.setTimeInMillis(at); k.setTimeInMillis(Math.max(at, after)); k.set(java.util.Calendar.HOUR_OF_DAY, t.get(java.util.Calendar.HOUR_OF_DAY)); k.set(java.util.Calendar.MINUTE, t.get(java.util.Calendar.MINUTE)); k.set(java.util.Calendar.SECOND, 0); k.set(java.util.Calendar.MILLISECOND, 0);
    int md = rec.optInt("md"); JSONArray days = rec.optJSONArray("days");
    for (int i = 0; i < 400; i++, k.add(java.util.Calendar.DATE, 1)) { boolean ok = md > 0 && k.get(java.util.Calendar.DATE) == md; if (days != null) for (int d = 0; d < days.length(); d++) if (days.getInt(d) + 1 == k.get(java.util.Calendar.DAY_OF_WEEK)) ok = true; if (ok && k.getTimeInMillis() > after) return k.getTimeInMillis(); }
    return 0;
  }
  static void show(Context c, String title) {
    NotificationManager m = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
    Uri snd = Settings.System.DEFAULT_ALARM_ALERT_URI; AudioAttributes aa = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
    int f = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
    PendingIntent full = PendingIntent.getActivity(c, 3, new Intent(c, RingActivity.class).putExtra("title", title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), f);
    PendingIntent off = PendingIntent.getBroadcast(c, 4, new Intent(c, AlarmReceiver.class).setAction("off"), f), nap = PendingIntent.getBroadcast(c, 5, new Intent(c, AlarmReceiver.class).setAction("nap").putExtra("title", title), f);
    Notification.Builder b = new Notification.Builder(c);
    try {
      Class<?> k = Class.forName("android.app.NotificationChannel"); Object ch = k.getConstructor(String.class, CharSequence.class, int.class).newInstance("alarm", "알람", 4);
      k.getMethod("setSound", Uri.class, AudioAttributes.class).invoke(ch, snd, aa); k.getMethod("enableVibration", boolean.class).invoke(ch, true); k.getMethod("setVibrationPattern", long[].class).invoke(ch, (Object) new long[]{0, 700, 500, 700, 500}); k.getMethod("setLockscreenVisibility", int.class).invoke(ch, 1);
      NotificationManager.class.getMethod("createNotificationChannel", k).invoke(m, ch);
      Notification.Builder.class.getMethod("setChannelId", String.class).invoke(b, "alarm"); Notification.Builder.class.getMethod("setTimeoutAfter", long.class).invoke(b, 300000L);
    } catch (Exception e) { android.util.Log.e("malil", "channel", e); }
    Notification n = b.setSmallIcon(R.drawable.st).setColor(0xFFFF6F43).setContentTitle(title.split("\n")[0]).setContentText("알람이 울리고 있어요").setCategory(Notification.CATEGORY_ALARM).setVisibility(Notification.VISIBILITY_PUBLIC).setOngoing(true).setContentIntent(full).setFullScreenIntent(full, true)
      .addAction(new Notification.Action.Builder(R.drawable.st, "끄기", off).build()).addAction(new Notification.Action.Builder(R.drawable.st, "5분 뒤 다시", nap).build()).build();
    n.flags |= Notification.FLAG_INSISTENT; m.notify(NID, n);
  }
  static void tidy(Context c, String title) {
    NotificationManager m = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE); Notification.Builder b = new Notification.Builder(c);
    try { Class<?> k = Class.forName("android.app.NotificationChannel"); NotificationManager.class.getMethod("createNotificationChannel", k).invoke(m, k.getConstructor(String.class, CharSequence.class, int.class).newInstance("tidy", "지난 알람 정리", 3)); Notification.Builder.class.getMethod("setChannelId", String.class).invoke(b, "tidy"); } catch (Exception e) { }
    PendingIntent p = PendingIntent.getActivity(c, 8, new Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    m.notify(title.hashCode(), b.setSmallIcon(R.drawable.st).setColor(0xFFFF6F43).setContentTitle("지난 알람을 꺼 주세요: " + title).setContentText("그대로 두면 다음 주에도 울립니다. 눌러서 시계 앱 열기").setContentIntent(p).setAutoCancel(true).build());
  }
  static void stop(Context c) { ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).cancel(NID); if (RingActivity.now != null) RingActivity.now.finish(); }
  static void nap(Context c, String title) { stop(c); set(c, 2, title, System.currentTimeMillis() + 300000L); }
}
