package kr.malil;
import android.app.*;
import android.app.job.*;
import android.content.*;
import android.media.AudioAttributes;
import android.net.Uri;
import android.os.Build;
import android.provider.*;
import org.json.*;
import java.util.regex.*;
/** 일정 설명의 [알람 N분 전] 표시를 읽어 다음에 울릴 알람 하나를 예약한다. 일정이 바뀌면 다시 계산한다. */
class Ring {
  static final Pattern TAG = Pattern.compile("\\[알람 (\\d+)분 전\\]");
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
    if (!Cal.ok(c)) return;
    try {
      long now = System.currentTimeMillis(), last = Math.max(now, Cal.pref(c).getLong("fired", 0)), best = Long.MAX_VALUE; String title = "";
      if (last > now + 120000) last = now;
      JSONArray l = Cal.list(c, now - 60000, now + 30L * 86400000L);
      for (int i = 0; i < l.length(); i++) {
        JSONObject e = l.getJSONObject(i); Matcher m = TAG.matcher(e.getString("desc")); if (e.getBoolean("allDay") || !m.find()) continue;
        long at = e.getLong("start") - Long.parseLong(m.group(1)) * 60000L; if (at <= last || at > best) continue;
        java.util.Calendar k = java.util.Calendar.getInstance(); k.setTimeInMillis(e.getLong("start"));
        String t = e.getString("title").replaceFirst("^알람: ", ""); if (e.getLong("start") != at) t = String.format("%d:%02d ", k.get(java.util.Calendar.HOUR_OF_DAY), k.get(java.util.Calendar.MINUTE)) + t;
        title = at == best ? title + "\n" + t : t; best = at;
      }
      if (best == Long.MAX_VALUE) ((AlarmManager) c.getSystemService(Context.ALARM_SERVICE)).cancel(fire(c, 1, "", 0)); else set(c, 1, title, best);
    } catch (Exception e) { android.util.Log.e("malil", "plan", e); }
    watch(c);
  }
  /** 캘린더가 바뀔 때, 그리고 세 시간마다 다시 계산한다. */
  static void watch(Context c) {
    JobScheduler j = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE); ComponentName n = new ComponentName(c, SyncJob.class);
    try {
      Class<?> k = Class.forName("android.app.job.JobInfo$TriggerContentUri"); Object u = k.getConstructor(Uri.class, int.class).newInstance(CalendarContract.CONTENT_URI, 1);
      JobInfo.Builder b = new JobInfo.Builder(1, n); JobInfo.Builder.class.getMethod("addTriggerContentUri", k).invoke(b, u);
      JobInfo.Builder.class.getMethod("setTriggerContentMaxDelay", long.class).invoke(b, 5000L); j.schedule(b.build());
    } catch (Exception e) { android.util.Log.e("malil", "watch", e); }
    boolean has = false; for (JobInfo i : j.getAllPendingJobs()) if (i.getId() == 2) has = true;
    if (!has) j.schedule(new JobInfo.Builder(2, n).setPeriodic(3 * 3600000L).setPersisted(true).build());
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
