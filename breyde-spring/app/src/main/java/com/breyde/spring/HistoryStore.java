package com.breyde.spring;
import android.content.*;import org.json.*;
public final class HistoryStore{
 private static final String PREF="activity_history",KEY="items";private HistoryStore(){}
 public static synchronized void add(Context c,String title,String detail){try{JSONArray a=get(c);JSONObject o=new JSONObject().put("title",title).put("detail",detail).put("time",java.text.DateFormat.getDateTimeInstance().format(new java.util.Date()));a.put(o);while(a.length()>100){JSONArray b=new JSONArray();for(int i=1;i<a.length();i++)b.put(a.get(i));a=b;}c.getSharedPreferences(PREF,0).edit().putString(KEY,a.toString()).apply();}catch(Exception ignored){}}
 public static synchronized JSONArray get(Context c){try{return new JSONArray(c.getSharedPreferences(PREF,0).getString(KEY,"[]"));}catch(Exception e){return new JSONArray();}}
 public static synchronized void clear(Context c){c.getSharedPreferences(PREF,0).edit().remove(KEY).apply();}
}