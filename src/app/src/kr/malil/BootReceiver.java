package kr.malil;
import android.content.*;
public class BootReceiver extends BroadcastReceiver { @Override public void onReceive(Context c, Intent i) { Ring.plan(c); } }
