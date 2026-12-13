package com.breyde.spring;

import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.*;
import android.widget.*;

public class MainActivity extends Activity {
    private final int bg=Color.rgb(10,12,15), card=Color.rgb(24,27,32), orange=Color.rgb(255,111,0), white=Color.WHITE, muted=Color.rgb(165,171,180);
    private final boolean[] days={false,true,true,true,true,true,false};
    private int hour=8, minute=0;
    private LinearLayout root;
    @Override public void onCreate(Bundle b){super.onCreate(b); getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);build(); askNotifications();}
    private void askNotifications(){if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},8);}
    private void build(){
        ScrollView scroll=new ScrollView(this); scroll.setBackgroundColor(bg);
        root=new LinearLayout(this);root.setOrientation(1);root.setPadding(22,28,22,32);scroll.addView(root);setContentView(scroll);
        TextView brand=txt("BREYDE",30,orange,true);root.addView(brand);
        TextView sub=txt("SPRING  ·  CONTROL TÉRMICO",13,white,true);root.addView(sub);
        gap(24); panel();
        TextView status=txt("CONEXIÓN DEL VEHÍCULO",12,orange,true);root.addView(status);
        TextView pending=txt("Sin vincular · El control remoto real aún no está conectado",14,muted,false);root.addView(pending);
        gap(20);
        TextView manual=txt("PREACONDICIONAMIENTO",17,white,true);root.addView(manual);
        Button start=button("ABRIR MY DACIA");root.addView(start);
        start.setOnClickListener(v->{new AlertDialog.Builder(this).setTitle("Control remoto pendiente").setMessage("Esta versión todavía no puede enviar órdenes al Dacia. Abre My Dacia para activar la calefacción manualmente.").setPositiveButton("ENTENDIDO",null).show();});
        gap(22);root.addView(txt("PROGRAMACIÓN SEMANAL",17,white,true));
        TextView note=txt("Elige los días y la hora para recibir un recordatorio. No activa el coche automáticamente.",13,muted,false);root.addView(note);
        gap(10);
        LinearLayout row=new LinearLayout(this);row.setOrientation(0);
        String[] names={"L","M","X","J","V","S","D"};
        for(int i=0;i<7;i++){final int ix=i; CheckBox cb=new CheckBox(this);cb.setText(names[i]);cb.setTextColor(white);cb.setButtonTintList(android.content.res.ColorStateList.valueOf(orange));cb.setChecked(days[i]);cb.setOnCheckedChangeListener((v,c)->days[ix]=c);row.addView(cb,new LinearLayout.LayoutParams(0,-2,1));}
        root.addView(row);
        Button time=button("HORA · 08:00");root.addView(time);
        time.setOnClickListener(v->new TimePickerDialog(this,(view,h,m)->{hour=h;minute=m;time.setText(String.format("HORA · %02d:%02d",h,m));},hour,minute,true).show());
        Button save=button("GUARDAR PROGRAMACIÓN");root.addView(save);save.setOnClickListener(v->{ScheduleStore.save(this,days,hour,minute);toast("Recordatorios guardados");});
        Button off=button("DESACTIVAR AVISOS");root.addView(off);off.setOnClickListener(v->{ScheduleStore.disable(this);toast("Avisos desactivados");});
        gap(24);root.addView(txt("ESTADO Y LIMITACIONES",15,orange,true));
        root.addView(txt("• Los avisos se programan en este móvil.\n• Android puede retrasarlos para ahorrar batería.\n• No se envían órdenes al vehículo desde esta versión.\n• La conexión oficial de terceros debe habilitarse y autorizarse antes de añadir el control remoto.",13,muted,false));
        gap(24);root.addView(txt("BREYDE SPRING 1.0.0  ·  Dacia Spring 2022",11,muted,false));
    }
    private void panel(){LinearLayout p=new LinearLayout(this);p.setOrientation(1);p.setPadding(18,18,18,18);p.setBackgroundColor(card);root.addView(p);TextView t=txt("CALEFACCIÓN",13,muted,true);p.addView(t);TextView big=txt("LISTA PARA PROGRAMAR",21,white,true);p.addView(big);TextView desc=txt("Recordatorios locales · Integración del coche pendiente",12,muted,false);p.addView(desc);}
    private TextView txt(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);t.setPadding(0,4,0,8);return t;}
    private Button button(String s){Button b=new Button(this);b.setText(s);b.setTextColor(white);b.setAllCaps(false);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(orange));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,8,0,8);b.setLayoutParams(lp);return b;}
    private void gap(int h){Space s=new Space(this);root.addView(s,new LinearLayout.LayoutParams(1,h));}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
}
