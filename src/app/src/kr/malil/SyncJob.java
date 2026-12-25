package kr.malil;
import android.app.job.*;
public class SyncJob extends JobService {
  @Override public boolean onStartJob(final JobParameters p) { new Thread() { @Override public void run() { Ring.plan(getApplicationContext()); jobFinished(p, false); } }.start(); return true; }
  @Override public boolean onStopJob(JobParameters p) { return false; }
}
