package com.breyde.spring;

import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.*;
import android.widget.*;
import android.net.Uri;
import android.provider.Settings;
import java.util.concurrent.*;

public class MainActivity extends Activity {
 private final int bg=Color.rgb(10,12,15),card=Color.rgb(24,27,32),orange=Color.rgb(255,111,0),white=Color.WHITE,muted=Color.rgb(165,171,180);
 private final boolean[] days={false,true,true,true,true,true,false};private int hour=8,minute=0;private LinearLayout root;private TextView status;private EditText email,pass,code;private RenaultApi api;private ExecutorService io=Executors.newSingleThreadExecutor();
 public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);api=new RenaultApi(this);build();askNotifications();}
 private void askNotifications(){if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},8);}
 private void build(){ScrollView sc=new ScrollView(this);sc.setBackgroundColor(bg);root=new LinearLayout(this);root.setOrientation(1);root.setPadding(22,25,22,32);sc.addView(root);setContentView(sc);
  root.addView(txt("BREYDE",30,orange,true));root.addView(txt("SPRING  ·  CONTROL TÉRMICO",13,white,true));gap(18);
  panel("CALEFACCIÓN REMOTA","Órdenes directas a la cuenta My Dacia");
  status=txt(api.vehicle(),14,muted,false);root.addView(status);
  email=edit("Correo de My Dacia");pass=edit("Contraseña My Dacia");pass.setInputType(129);root.addView(email);root.addView(pass);
  Button link=button("VINCULAR CUENTA DACIA");root.addView(link);link.setOnClickListener(v->run(()->api.login(email.getText().toString().trim(),pass.getText().toString()),res->{if(res.startsWith("CODE:")){status.setText("Verificación enviada a "+res.substring(5));code=edit("Código recibido por correo");root.addView(code);Button verify=button("VERIFICAR Y CONECTAR");root.addView(verify);verify.setOnClickListener(w->run(()->api.verifyCode(code.getText().toString().trim()),done->{status.setText(done);buildControls();}));}else{status.setText(res);buildControls();}}));
  gap(12);controls();
  gap(20);root.addView(txt("PROGRAMACIÓN SEMANAL",17,white,true));root.addView(txt("A la hora elegida, BREYDE enviará la orden de climatización al vehículo. El móvil debe tener conexión a Internet y no estar restringido en segundo plano.",13,muted,false));
  LinearLayout row=new LinearLayout(this);String[] ns={"L","M","X","J","V","S","D"};for(int i=0;i<7;i++){final int ix=i;CheckBox cb=new CheckBox(this);cb.setText(ns[i]);cb.setTextColor(white);cb.setButtonTintList(android.content.res.ColorStateList.valueOf(orange));cb.setChecked(days[i]);cb.setOnCheckedChangeListener((x,c)->days[ix]=c);row.addView(cb,new LinearLayout.LayoutParams(0,-2,1));}root.addView(row);
  Button time=button("HORA · 08:00");root.addView(time);time.setOnClickListener(v->new TimePickerDialog(this,(x,h,m)->{hour=h;minute=m;time.setText(String.format("HORA · %02d:%02d",h,m));},hour,minute,true).show());
  Button save=button("GUARDAR Y ACTIVAR");root.addView(save);save.setOnClickListener(v->{if(Build.VERSION.SDK_INT>=31){AlarmManager am=(AlarmManager)getSystemService(ALARM_SERVICE);if(!am.canScheduleExactAlarms()){startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));toast("Autoriza las alarmas exactas y vuelve a pulsar Guardar.");return;}}ScheduleStore.save(this,days,hour,minute);toast("Programación semanal activada");});
  Button off=button("DESACTIVAR PROGRAMACIÓN");root.addView(off);off.setOnClickListener(v->{ScheduleStore.disable(this);toast("Programación desactivada");});
  gap(22);root.addView(txt("BREYDE SPRING  ·  2022",11,muted,false));
 }
 private void controls(){Button on=button("ENCENDER CALEFACCIÓN");root.addView(on);on.setOnClickListener(v->run(()->api.hvacStart(),this::toast));Button stop=button("DETENER CLIMATIZACIÓN");root.addView(stop);stop.setOnClickListener(v->run(()->api.hvacStop(),this::toast));}
 private void buildControls(){status.setText(api.vehicle());}
 private interface Work{String go()throws Exception;}private interface Done{void ok(String s);}
 private void run(Work w,Done d){toast("Conectando con Dacia…");io.execute(()->{try{String s=w.go();runOnUiThread(()->d.ok(s));}catch(Exception e){runOnUiThread(()->new AlertDialog.Builder(this).setTitle("BREYDE SPRING").setMessage(e.getMessage()).setPositiveButton("ACEPTAR",null).show());}});}
 private EditText edit(String hint){EditText e=new EditText(this);e.setSingleLine(true);e.setHint(hint);e.setHintTextColor(muted);e.setTextColor(white);e.setPadding(14,12,14,12);e.setBackgroundTintList(android.content.res.ColorStateList.valueOf(orange));root.addView(e);return e;}
 private void panel(String a,String b){LinearLayout p=new LinearLayout(this);p.setOrientation(1);p.setPadding(18,18,18,18);p.setBackgroundColor(card);root.addView(p);p.addView(txt(a,16,orange,true));p.addView(txt(b,13,muted,false));}
 private TextView txt(String s,int z,int c,boolean b){TextView t=new TextView(this);t.setText(s);t.setTextSize(z);t.setTextColor(c);if(b)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);t.setPadding(0,4,0,8);return t;}
 private Button button(String s){Button b=new Button(this);b.setText(s);b.setTextColor(white);b.setAllCaps(false);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(orange));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,7,0,7);b.setLayoutParams(p);return b;}
 private void gap(int h){Space s=new Space(this);root.addView(s,new LinearLayout.LayoutParams(1,h));}private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
}