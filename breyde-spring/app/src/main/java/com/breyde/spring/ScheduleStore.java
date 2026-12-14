package com.breyde.spring;
import android.app.*;import android.content.*;import android.os.Build;import java.util.*;
public final class ScheduleStore {
 private static final String PREF="weekly_schedule";private ScheduleStore(){}
 public static void save(Context c,boolean[] days,int h,int m){save(c,days,h,m,20);}
 public static void save(Context c,boolean[] days,int h,int m,int temp){StringBuilder s=new StringBuilder();for(int i=0;i<7;i++)if(days[i]){if(s.length()>0)s.append(",");s.append(i);}c.getSharedPreferences(PREF,0).edit().putString("days",s.toString()).putInt("hour",h).putInt("minute",m).putInt("temperature",temp).putBoolean("enabled",true).apply();rescheduleAll(c);}
 public static boolean[] getDays(Context c){boolean[] out=new boolean[7];String s=c.getSharedPreferences(PREF,0).getString("days","1,2,3,4,5");for(String x:s.split(","))try{int i=Integer.parseInt(x);if(i>=0&&i<7)out[i]=true;}catch(Exception ignored){}return out;}
 public static int getHour(Context c){return c.getSharedPreferences(PREF,0).getInt("hour",8);}
 public static int getMinute(Context c){return c.getSharedPreferences(PREF,0).getInt("minute",0);}
 public static int getTemperature(Context c){return c.getSharedPreferences(PREF,0).getInt("temperature",20);}
 public static boolean isEnabled(Context c){return c.getSharedPreferences(PREF,0).getBoolean("enabled",false);}
 public static void enable(Context c){c.getSharedPreferences(PREF,0).edit().putBoolean("enabled",true).apply();rescheduleAll(c);}
 public static void disable(Context c){c.getSharedPreferences(PREF,0).edit().putBoolean("enabled",false).apply();AlarmManager a=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);for(int i=0;i<7;i++)a.cancel(pending(c,i));}
 public static void rescheduleAll(Context c){SharedPreferences p=c.getSharedPreferences(PREF,0);AlarmManager a=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);for(int i=0;i<7;i++){a.cancel(pending(c,i));if(!p.getBoolean("enabled",false))continue;String d=p.getString("days","");if(!Arrays.asList(d.split(",")).contains(String.valueOf(i)))continue;Calendar n=Calendar.getInstance(),t=(Calendar)n.clone();int wd=((i+1)%7)+1;int delta=(wd-n.get(Calendar.DAY_OF_WEEK)+7)%7;t.add(Calendar.DAY_OF_YEAR,delta);t.set(Calendar.HOUR_OF_DAY,p.getInt("hour",8));t.set(Calendar.MINUTE,p.getInt("minute",0));t.set(Calendar.SECOND,0);t.set(Calendar.MILLISECOND,0);if(!t.after(n))t.add(Calendar.DAY_OF_YEAR,7);long at=t.getTimeInMillis();if(Build.VERSION.SDK_INT>=23){if(a.canScheduleExactAlarms())a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pending(c,i));else a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pending(c,i));}else a.set(AlarmManager.RTC_WAKEUP,at,pending(c,i));}}
 private static PendingIntent pending(Context c,int i){return PendingIntent.getBroadcast(c,100+i,new Intent(c,ReminderReceiver.class).putExtra("day",i),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
}