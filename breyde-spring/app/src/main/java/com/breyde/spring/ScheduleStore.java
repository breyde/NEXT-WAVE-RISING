package com.breyde.spring;

import android.app.*;
import android.content.*;
import java.util.*;

public final class ScheduleStore {
    private static final String PREF = "weekly_schedule";
    private ScheduleStore() {}
    public static void save(Context c, boolean[] days, int hour, int minute) {
        StringBuilder s = new StringBuilder();
        for (int i=0;i<7;i++) if(days[i]) { if(s.length()>0)s.append(","); s.append(i); }
        c.getSharedPreferences(PREF,0).edit().putString("days",s.toString()).putInt("hour",hour).putInt("minute",minute).putBoolean("enabled",true).apply();
        rescheduleAll(c);
    }
    public static void disable(Context c) {
        c.getSharedPreferences(PREF,0).edit().putBoolean("enabled",false).apply();
        AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        for(int i=0;i<7;i++) am.cancel(pending(c,i));
    }
    public static void rescheduleAll(Context c) {
        SharedPreferences p=c.getSharedPreferences(PREF,0);
        AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        for(int i=0;i<7;i++) {
            am.cancel(pending(c,i));
            if(!p.getBoolean("enabled",false)) continue;
            String days=p.getString("days","");
            if(!Arrays.asList(days.split(",")).contains(String.valueOf(i))) continue;
            Calendar now=Calendar.getInstance(), next=(Calendar)now.clone();
            // UI index 0=Monday; Calendar uses Sunday=1.
            int calendarDay=((i+1)%7)+1;
            int delta=(calendarDay-now.get(Calendar.DAY_OF_WEEK)+7)%7;
            next.add(Calendar.DAY_OF_YEAR,delta);
            next.set(Calendar.HOUR_OF_DAY,p.getInt("hour",8));
            next.set(Calendar.MINUTE,p.getInt("minute",0));
            next.set(Calendar.SECOND,0); next.set(Calendar.MILLISECOND,0);
            if(!next.after(now)) next.add(Calendar.DAY_OF_YEAR,7);
            am.setInexactRepeating(AlarmManager.RTC_WAKEUP,next.getTimeInMillis(),AlarmManager.INTERVAL_DAY*7,pending(c,i));
        }
    }
    private static PendingIntent pending(Context c,int id) {
        Intent in=new Intent(c,ReminderReceiver.class).putExtra("day",id);
        return PendingIntent.getBroadcast(c,100+id,in,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
}
