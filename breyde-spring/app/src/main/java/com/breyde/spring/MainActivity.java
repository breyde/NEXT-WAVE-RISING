package com.breyde.spring;

import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import android.net.Uri;
import android.provider.Settings;
import java.util.concurrent.*;
import org.json.JSONObject;

public class MainActivity extends Activity {
 private final int bg=Color.rgb(12,17,25), panel=Color.rgb(25,34,45), panel2=Color.rgb(34,44,57), orange=Color.rgb(255,112,32), white=Color.WHITE, muted=Color.rgb(158,172,188), green=Color.rgb(65,210,139);
 private final boolean[] days={false,true,true,true,true,true,false};
 private int hour=8,minute=0;
 private LinearLayout root;
 private TextView status,vehicleName,linkState,batteryValue,batteryRange,batteryCharge,batteryTime,batteryUpdated,climateStatus;
 private BatteryRing batteryProgress;
 private RenaultApi api;
 private final ExecutorService io=Executors.newSingleThreadExecutor();
 private boolean refreshing=false;

 @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);api=new RenaultApi(this);render();askNotifications();}
 @Override protected void onResume(){super.onResume();if(api!=null&&api.isLinked())refreshVehicleData();}
 private void askNotifications(){if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},8);}

 private void render(){
  getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
  getWindow().getDecorView().setSystemUiVisibility(0);
  root=col();root.setPadding(dp(14),dp(7),dp(14),dp(5));root.setBackgroundColor(bg);setContentView(root);
  LinearLayout header=row();header.setGravity(Gravity.CENTER_VERTICAL);root.addView(header,new LinearLayout.LayoutParams(-1,dp(43)));
  LinearLayout labels=col();header.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
  labels.addView(text("MI DACIA",10,muted,true));labels.addView(text("SPRING ELÉCTRICO",21,white,true));
  linkState=text(api.isLinked()?"● CONECTADO":"○ SIN VINCULAR",10,api.isLinked()?green:muted,true);linkState.setGravity(Gravity.CENTER);linkState.setPadding(dp(10),dp(6),dp(10),dp(6));linkState.setBackground(solid(Color.rgb(25,65,53),22));header.addView(linkState);
  gap(5);
  LinearLayout hero=col();hero.setGravity(Gravity.CENTER);hero.setPadding(dp(7),dp(2),dp(7),dp(5));hero.setBackground(gradient(new int[]{Color.rgb(27,43,54),Color.rgb(12,19,28)},22));root.addView(hero,new LinearLayout.LayoutParams(-1,dp(190)));
  ImageView car=new ImageView(this);car.setScaleType(ImageView.ScaleType.FIT_CENTER);LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,dp(137));hero.addView(car,cp);loadCarImage(car);
  car.setCameraDistance(dp(9000));android.animation.ObjectAnimator spin=android.animation.ObjectAnimator.ofFloat(car,"rotationY",0f,360f);spin.setDuration(14000);spin.setRepeatCount(android.animation.ValueAnimator.INFINITE);spin.setInterpolator(new android.view.animation.LinearInterpolator());spin.start();
  vehicleName=text(api.isLinked()?api.vehicle():"Dacia Spring · 2022",15,white,true);vehicleName.setGravity(Gravity.CENTER);hero.addView(vehicleName);
  status=text(api.isLinked()?"Conexión guardada en este dispositivo":"Vincula tu cuenta My Dacia",10,muted,false);status.setGravity(Gravity.CENTER);hero.addView(status);
  if(!api.isLinked()){TextView connect=text("VINCULAR MI DACIA  +",10,orange,true);hero.addView(connect);connect.setOnClickListener(v->loginDialog());}
  gap(8);
  LinearLayout battery=card();battery.setPadding(dp(13),dp(10),dp(13),dp(9));root.addView(battery);
  LinearLayout bh=row();bh.setGravity(Gravity.CENTER_VERTICAL);battery.addView(bh);
  bh.addView(text("ESTADO DE CARGA",13,muted,true),new LinearLayout.LayoutParams(0,-2,1));
  TextView refresh=text("↻ ACTUALIZAR",10,orange,true);bh.addView(refresh);refresh.setOnClickListener(v->refreshVehicleData());
  LinearLayout bm=row();bm.setGravity(Gravity.CENTER_VERTICAL);battery.addView(bm);
  FrameLayout ring=new FrameLayout(this);LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(dp(82),dp(82));rp.rightMargin=dp(12);bm.addView(ring,rp);
  batteryProgress=new BatteryRing(this);ring.addView(batteryProgress,new FrameLayout.LayoutParams(dp(78),dp(78),Gravity.CENTER));
  TextView batteryIcon=text("▣",27,green,true);batteryIcon.setGravity(Gravity.CENTER);ring.addView(batteryIcon,new FrameLayout.LayoutParams(-1,-1));
  LinearLayout bi=col();bm.addView(bi,new LinearLayout.LayoutParams(0,-2,1));
  batteryValue=text("— %",31,white,true);bi.addView(batteryValue);
  batteryCharge=text("NO ESTÁ CARGANDO",11,orange,true);bi.addView(batteryCharge);
  LinearLayout metrics=row();battery.addView(metrics);
  LinearLayout remaining=col();metrics.addView(remaining,new LinearLayout.LayoutParams(0,-2,1));remaining.addView(text("TIEMPO RESTANTE",9,muted,true));batteryTime=text("No disponible",12,white,true);remaining.addView(batteryTime);
  View div=new View(this);div.setBackgroundColor(Color.rgb(65,77,91));metrics.addView(div,new LinearLayout.LayoutParams(dp(1),dp(30)));
  LinearLayout range=col();LinearLayout.LayoutParams rg=new LinearLayout.LayoutParams(0,-2,1);rg.leftMargin=dp(12);metrics.addView(range,rg);range.addView(text("RANGO ESTIMADO",9,muted,true));batteryRange=text("— km",12,white,true);range.addView(batteryRange);
  batteryUpdated=text(api.isLinked()?"Consultando Dacia…":"Vincula el coche para consultar datos",9,muted,false);battery.addView(batteryUpdated);
  gap(8);
  LinearLayout climate=card();climate.setPadding(dp(13),dp(9),dp(13),dp(9));root.addView(climate);
  LinearLayout ch=row();ch.setGravity(Gravity.CENTER_VERTICAL);climate.addView(ch);
  TextView snow=text("❄",23,Color.rgb(130,190,235),true);snow.setPadding(dp(8),dp(3),dp(8),dp(3));snow.setBackground(solid(panel2,10));ch.addView(snow);
  LinearLayout ct=col();ct.setPadding(dp(10),0,0,0);ch.addView(ct);ct.addView(text("CLIMATIZACIÓN",14,white,true));ct.addView(text("Control remoto del habitáculo",10,muted,false));
  climateStatus=text("Estado actual: consulta pendiente",10,muted,false);climate.addView(climateStatus);
  LinearLayout ca=row();LinearLayout.LayoutParams cap=new LinearLayout.LayoutParams(-1,dp(42));cap.topMargin=dp(4);climate.addView(ca,cap);
  Button start=primary("ENCENDER");start.setTextSize(10);start.setPadding(0,0,0,0);start.setLayoutParams(new LinearLayout.LayoutParams(0,dp(42),1));ca.addView(start);start.setOnClickListener(v->confirmAction(true));
  Button stop=secondary("DETENER");stop.setTextSize(10);stop.setPadding(0,0,0,0);LinearLayout.LayoutParams slp=new LinearLayout.LayoutParams(0,dp(42),1);slp.leftMargin=dp(7);stop.setLayoutParams(slp);ca.addView(stop);stop.setOnClickListener(v->confirmAction(false));
  gap(8);
  LinearLayout schedule=card();schedule.setPadding(dp(13),dp(9),dp(13),dp(9));root.addView(schedule,new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout sh=row();sh.setGravity(Gravity.CENTER_VERTICAL);schedule.addView(sh);
  TextView cal=text("▦",21,orange,true);sh.addView(cal);
  LinearLayout st=col();st.setPadding(dp(9),0,0,0);sh.addView(st);st.addView(text("PROGRAMACIÓN SEMANAL",13,white,true));st.addView(text("Encendido automático a la hora elegida",10,muted,false));
  LinearLayout dayRow=row();dayRow.setGravity(Gravity.CENTER);schedule.addView(dayRow);
  String[] dayLabels={"L","M","X","J","V","S","D"};
  for(int i=0;i<7;i++){final int ix=i;CheckBox cb=new CheckBox(this);cb.setText(dayLabels[i]);cb.setTextSize(11);cb.setTextColor(white);cb.setMinHeight(dp(34));cb.setButtonTintList(android.content.res.ColorStateList.valueOf(orange));cb.setChecked(days[i]);cb.setOnCheckedChangeListener((b,v)->days[ix]=v);dayRow.addView(cb,new LinearLayout.LayoutParams(0,dp(36),1));}
  Button time=secondary(String.format("◷  HORA DE ENCENDIDO   %02d:%02d",hour,minute));time.setTextSize(10);time.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(38)));schedule.addView(time);time.setOnClickListener(v->new TimePickerDialog(this,(x,h,m)->{hour=h;minute=m;time.setText(String.format("◷  HORA DE ENCENDIDO   %02d:%02d",h,m));},hour,minute,true).show());
  LinearLayout sa=row();LinearLayout.LayoutParams sap=new LinearLayout.LayoutParams(-1,dp(42));sap.topMargin=dp(5);schedule.addView(sa,sap);
  Button save=primary("GUARDAR");save.setTextSize(10);save.setLayoutParams(new LinearLayout.LayoutParams(0,dp(42),1));sa.addView(save);save.setOnClickListener(v->saveSchedule());
  Button disable=secondary("DESACTIVAR");disable.setTextSize(10);LinearLayout.LayoutParams dlp=new LinearLayout.LayoutParams(0,dp(42),1);dlp.leftMargin=dp(7);disable.setLayoutParams(dlp);sa.addView(disable);disable.setOnClickListener(v->{ScheduleStore.disable(this);toast("Programación desactivada");});
  LinearLayout nav=row();nav.setGravity(Gravity.CENTER);nav.setBackground(solid(Color.rgb(17,25,35),14));LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(-1,dp(47));np.topMargin=dp(6);root.addView(nav,np);
  String[] navIcons={"⌂","🚘","▦","♙"};String[] navNames={"INICIO","COCHE","HORARIO","CUENTA"};
  for(int i=0;i<4;i++){final int ix=i;TextView item=text(navIcons[i]+"\n"+navNames[i],9,i==1?orange:muted,true);item.setGravity(Gravity.CENTER);nav.addView(item,new LinearLayout.LayoutParams(0,-1,1));if(i==3)item.setOnClickListener(v->settingsDialog());}
  if(api.isLinked())refreshVehicleData();
 }


 private class BatteryRing extends View {
  private final android.graphics.Paint p=new android.graphics.Paint(3);
  private int level=-1;
  BatteryRing(Context c){super(c);setLayerType(View.LAYER_TYPE_SOFTWARE,null);}
  void setLevel(int value){level=value;invalidate();}
  @Override protected void onDraw(android.graphics.Canvas canvas){super.onDraw(canvas);float w=getWidth(),h=getHeight(),cx=w/2,cy=h/2,r=Math.min(w,h)*.42f;p.setStyle(android.graphics.Paint.Style.STROKE);p.setStrokeWidth(dp(7));p.setStrokeCap(android.graphics.Paint.Cap.ROUND);p.setColor(Color.rgb(53,69,81));canvas.drawArc(cx-r,cy-r,cx+r,cy+r,-90,360,false,p);if(level>=0){p.setColor(green);canvas.drawArc(cx-r,cy-r,cx+r,cy+r,-90,360f*Math.max(0,Math.min(100,level))/100f,false,p);}}
 }

 private LinearLayout card(){LinearLayout l=col();l.setPadding(dp(16),dp(15),dp(16),dp(15));l.setBackground(gradient(new int[]{panel,Color.rgb(22,30,40)},18));return l;}
 private void loadCarImage(ImageView target){
  io.execute(()->{try{
   java.net.URL u=new java.net.URL("https://1.bp.blogspot.com/-rzg-k1rNd24/YYhwvlL26VI/AAAAAAAAev0/f9SsewGwXKEtizA1PnEHRL-7Gb4BkNZ1ACLcBGAsYHQ/s1061/dacia-spring-noir-magma.jpg");
   java.net.HttpURLConnection c=(java.net.HttpURLConnection)u.openConnection();c.setConnectTimeout(12000);c.setReadTimeout(15000);c.setInstanceFollowRedirects(true);
   android.graphics.Bitmap source=android.graphics.BitmapFactory.decodeStream(c.getInputStream());c.disconnect();
   if(source!=null){
    android.graphics.Bitmap bmp=source.copy(android.graphics.Bitmap.Config.ARGB_8888,true);
    int w=bmp.getWidth(),h=bmp.getHeight();int[] px=new int[w*h];bmp.getPixels(px,0,w,0,0,w,h);
    for(int i=0;i<px.length;i++){int col=px[i],r=Color.red(col),g=Color.green(col),b=Color.blue(col);if(r>226&&g>226&&b>226)px[i]=Color.TRANSPARENT;}
    bmp.setPixels(px,0,w,0,0,w,h);
    runOnUiThread(()->target.setImageBitmap(bmp));
   }
  }catch(Exception ignored){}});
 }
 private void refreshVehicleData(){
  if(!api.isLinked()||refreshing)return;refreshing=true;
  if(batteryUpdated!=null)batteryUpdated.setText("Consultando datos reales de Dacia…");
  io.execute(()->{try{
   JSONObject data=api.batteryStatus();JSONObject a=data.optJSONObject("attributes");if(a==null)a=data;
   int level=firstInt(a,"batteryLevel","stateOfCharge","chargeLevel","soc");
   int range=firstInt(a,"batteryAutonomy","batteryRange","autonomy","range");
   int remaining=firstInt(a,"chargingRemainingTime","remainingChargingTime","chargingTime");
   String charge=firstString(a,"chargingStatus","batteryStatus","chargingState","plugStatus");
   boolean isCharging=(charge.toLowerCase().contains("charg")&&!charge.toLowerCase().contains("not"))||charge.equals("1");
   boolean plugged=charge.toLowerCase().contains("plug")||charge.toLowerCase().contains("connected")||charge.equals("1");
   String stamp=firstString(a,"timestamp","lastUpdateTime","updatedAt");
   runOnUiThread(()->{
    if(batteryValue!=null){batteryValue.setText(level>=0?level+"%":"— %");batteryProgress.setLevel(level);batteryCharge.setText(isCharging?"⚡  CARGANDO":(plugged?"🔌  CONECTADO · SIN CARGA":"○  NO ESTÁ CARGANDO"));batteryRange.setText(range>=0?range+" km":"No disponible");batteryTime.setText(remaining>0?(remaining/60)+" h "+(remaining%60)+" min":"No disponible");batteryUpdated.setText(stamp.isEmpty()?"Datos consultados en Dacia":"Actualizado: "+stamp.replace("T"," ").replace("Z"," UTC"));}
    refreshing=false;
   });
  }catch(Exception e){runOnUiThread(()->{if(batteryUpdated!=null)batteryUpdated.setText("Dacia no facilitó los datos de batería: "+(e.getMessage()==null?"error de conexión":e.getMessage()));refreshing=false;});}});
 }
 private int firstInt(JSONObject j,String... keys){for(String k:keys){Object v=j.opt(k);if(v instanceof Number)return ((Number)v).intValue();if(v instanceof String)try{return (int)Double.parseDouble((String)v);}catch(Exception ignored){}}return -1;}
 private String firstString(JSONObject j,String... keys){for(String k:keys){Object v=j.opt(k);if(v!=null&&!JSONObject.NULL.equals(v)){String s=String.valueOf(v);if(!s.isEmpty()&&!s.equals("-1"))return s;}}return "";}
 private void loginDialog(){
  LinearLayout box=col();box.setPadding(dp(8),dp(4),dp(8),0);
  EditText email=edit("Correo de My Dacia");EditText pass=edit("Contraseña");pass.setInputType(129);box.addView(email);box.addView(pass);
  new AlertDialog.Builder(this).setTitle("Vincular My Dacia").setMessage("Tus datos se usan para iniciar sesión directamente con Dacia. No se muestran en la pantalla principal.").setView(box).setNegativeButton("Cancelar",null).setPositiveButton("Continuar",(d,w)->run(()->api.login(email.getText().toString().trim(),pass.getText().toString()),res->{if(res.startsWith("CODE:"))verificationDialog(res.substring(5));else{toast(res);render();}})).show();
 }
 private void verificationDialog(String destination){
  EditText code=edit("Código recibido por correo");
  new AlertDialog.Builder(this).setTitle("Verificación de My Dacia").setMessage("Introduce el código enviado a "+destination).setView(code).setNegativeButton("Cancelar",null).setPositiveButton("Verificar",(d,w)->run(()->api.verifyCode(code.getText().toString().trim()),res->{toast(res);render();})).show();
 }
 private void settingsDialog(){
  if(!api.isLinked()){loginDialog();return;}
  new AlertDialog.Builder(this).setTitle("Cuenta y vehículo").setMessage(api.vehicle()+"\n\nLa sesión está guardada de forma cifrada en este dispositivo.").setPositiveButton("Volver a vincular",(d,w)->loginDialog()).setNegativeButton("Cerrar",null).show();
 }
 private void confirmAction(boolean start){
  if(!api.isLinked()){loginDialog();return;}
  new AlertDialog.Builder(this).setTitle(start?"Encender climatización":"Detener climatización").setMessage(start?"¿Enviar ahora la orden de encendido a tu Dacia Spring?":"¿Enviar la orden para detener la climatización?").setNegativeButton("Cancelar",null).setPositiveButton("Confirmar",(d,w)->run(()->start?api.hvacStart():api.hvacStop(),res->new AlertDialog.Builder(this).setTitle("BREYDE SPRING").setMessage(res).setPositiveButton("Aceptar",null).show())).show();
 }
 private void saveSchedule(){
  if(!api.isLinked()){loginDialog();return;}
  if(Build.VERSION.SDK_INT>=31){AlarmManager am=(AlarmManager)getSystemService(ALARM_SERVICE);if(!am.canScheduleExactAlarms()){startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));toast("Autoriza las alarmas exactas y vuelve a guardar.");return;}}
  ScheduleStore.save(this,days,hour,minute);toast("Programación semanal guardada.");
 }
 private interface Work{String go()throws Exception;}private interface Done{void ok(String s);}
 private void run(Work w,Done d){toast("Conectando con Dacia…");io.execute(()->{try{String s=w.go();runOnUiThread(()->d.ok(s));}catch(Exception e){runOnUiThread(()->new AlertDialog.Builder(this).setTitle("BREYDE SPRING").setMessage(e.getMessage()==null?"No se pudo completar la operación.":e.getMessage()).setPositiveButton("Aceptar",null).show());}});}
 private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(0);return l;}
 private LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);return l;}
 private TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);t.setPadding(0,dp(2),0,dp(3));return t;}
 private EditText edit(String hint){EditText e=new EditText(this);e.setSingleLine(true);e.setHint(hint);e.setHintTextColor(muted);e.setTextColor(white);e.setPadding(dp(12),dp(9),dp(12),dp(9));e.setBackground(solid(panel2,12));return e;}
 private Button primary(String s){Button b=new Button(this);b.setText(s);b.setTextColor(Color.WHITE);b.setTextSize(13);b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);b.setAllCaps(false);b.setBackground(solid(orange,14));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(52));p.topMargin=dp(9);b.setLayoutParams(p);return b;}
 private Button secondary(String s){Button b=new Button(this);b.setText(s);b.setTextColor(white);b.setTextSize(12);b.setAllCaps(false);b.setBackground(solid(panel2,14));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(48));p.topMargin=dp(8);b.setLayoutParams(p);return b;}
 private GradientDrawable solid(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
 private GradientDrawable gradient(int[] colors,int radius){GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,colors);d.setCornerRadius(dp(radius));d.setStroke(dp(1),Color.rgb(55,66,79));return d;}
 private void gap(int h){Space s=new Space(this);root.addView(s,new LinearLayout.LayoutParams(1,dp(h)));}
 private void gapIn(LinearLayout l,int h){Space s=new Space(this);l.addView(s,new LinearLayout.LayoutParams(1,dp(h)));}
 private int dp(int v){return (int)(v*getResources().getDisplayMetrics().density+.5f);}
 private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
 @Override protected void onDestroy(){super.onDestroy();io.shutdown();}
}
