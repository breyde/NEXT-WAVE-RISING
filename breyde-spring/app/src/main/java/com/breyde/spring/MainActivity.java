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
  ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(bg);
  root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(18),dp(15),dp(18),dp(18));scroll.addView(root);setContentView(scroll);

  LinearLayout header=row();header.setGravity(Gravity.CENTER_VERTICAL);root.addView(header);
  LinearLayout labels=col();header.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
  labels.addView(text("MI DACIA",11,muted,true));
  labels.addView(text("SPRING ELÉCTRICO",23,white,true));
  linkState=text(api.isLinked()?"● CONECTADO":"○ SIN VINCULAR",11,api.isLinked()?green:muted,true);linkState.setGravity(Gravity.CENTER);linkState.setPadding(dp(12),dp(8),dp(12),dp(8));linkState.setBackground(solid(Color.rgb(25,65,53),22));header.addView(linkState);
  gap(7);

  LinearLayout hero=col();hero.setGravity(Gravity.CENTER);hero.setPadding(dp(8),dp(4),dp(8),dp(12));hero.setBackground(gradient(new int[]{Color.rgb(29,43,54),Color.rgb(13,20,29)},22));root.addView(hero);
  ImageView car=new ImageView(this);car.setScaleType(ImageView.ScaleType.FIT_CENTER);car.setAdjustViewBounds(true);LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,dp(220));hero.addView(car,cp);loadCarImage(car);
  vehicleName=text(api.isLinked()?api.vehicle():"Dacia Spring · 2022",17,white,true);vehicleName.setGravity(Gravity.CENTER);hero.addView(vehicleName);
  status=text(api.isLinked()?"Conexión guardada en este dispositivo":"Vincula tu cuenta My Dacia para conectar el vehículo.",12,muted,false);status.setGravity(Gravity.CENTER);hero.addView(status);
  if(!api.isLinked()){Button connect=primary("VINCULAR MI DACIA");hero.addView(connect);connect.setOnClickListener(v->loginDialog());}
  gap(16);

  // Live battery and charging card
  LinearLayout battery=card();root.addView(battery);
  LinearLayout batteryHead=row();batteryHead.setGravity(Gravity.CENTER_VERTICAL);battery.addView(batteryHead);
  batteryHead.addView(text("ESTADO DE CARGA",15,muted,true),new LinearLayout.LayoutParams(0,-2,1));
  TextView refresh=text("↻ ACTUALIZAR",11,orange,true);batteryHead.addView(refresh);refresh.setOnClickListener(v->refreshVehicleData());
  gapIn(battery,10);
  LinearLayout batteryMain=row();batteryMain.setGravity(Gravity.CENTER_VERTICAL);battery.addView(batteryMain);
  FrameLayout ring=new FrameLayout(this);LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(dp(104),dp(104));rp.rightMargin=dp(16);batteryMain.addView(ring,rp);
  batteryProgress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);batteryProgress.setMax(100);batteryProgress.setProgress(0);batteryProgress.setProgressTintList(android.content.res.ColorStateList.valueOf(green));batteryProgress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(52,68,79)));batteryProgress.setRotation(-90);FrameLayout.LayoutParams bp=new FrameLayout.LayoutParams(dp(94),dp(94),Gravity.CENTER);ring.addView(batteryProgress,bp);
  TextView batteryIcon=text("▣",35,green,true);batteryIcon.setGravity(Gravity.CENTER);ring.addView(batteryIcon,new FrameLayout.LayoutParams(-1,-1));
  LinearLayout batteryInfo=col();batteryMain.addView(batteryInfo,new LinearLayout.LayoutParams(0,-2,1));
  batteryValue=text("— %",36,white,true);batteryInfo.addView(batteryValue);
  batteryCharge=text("Estado de carga no disponible",13,orange,true);batteryInfo.addView(batteryCharge);
  gapIn(battery,8);
  LinearLayout metrics=row();battery.addView(metrics);
  LinearLayout remaining=col();metrics.addView(remaining,new LinearLayout.LayoutParams(0,-2,1));remaining.addView(text("TIEMPO RESTANTE",10,muted,true));batteryTime=text("No disponible",14,white,true);remaining.addView(batteryTime);
  View divider=new View(this);divider.setBackgroundColor(Color.rgb(65,77,91));metrics.addView(divider,new LinearLayout.LayoutParams(dp(1),dp(38)));
  LinearLayout range=col();LinearLayout.LayoutParams rg=new LinearLayout.LayoutParams(0,-2,1);rg.leftMargin=dp(14);metrics.addView(range,rg);range.addView(text("AUTONOMÍA ESTIMADA",10,muted,true));batteryRange=text("— km",14,white,true);range.addView(batteryRange);
  gapIn(battery,10);
  batteryUpdated=text(api.isLinked()?"Pulsa actualizar para consultar Dacia":"Vincula el coche para consultar la batería",11,muted,false);battery.addView(batteryUpdated);
  gap(16);

  // Climate card
  LinearLayout climate=card();root.addView(climate);
  LinearLayout climateTitle=row();climateTitle.setGravity(Gravity.CENTER_VERTICAL);climate.addView(climateTitle);
  TextView snow=text("❄",27,Color.rgb(130,190,235),true);snow.setPadding(dp(10),dp(6),dp(10),dp(6));snow.setBackground(solid(panel2,12));climateTitle.addView(snow);
  LinearLayout ct=col();ct.setPadding(dp(12),0,0,0);climateTitle.addView(ct);ct.addView(text("CLIMATIZACIÓN",17,white,true));ct.addView(text("Control remoto del habitáculo",12,muted,false));
  climateStatus=text("Estado actual: consulta pendiente",12,muted,false);LinearLayout.LayoutParams csp=new LinearLayout.LayoutParams(-1,-2);csp.topMargin=dp(10);climate.addView(climateStatus,csp);
  LinearLayout climateActions=row();LinearLayout.LayoutParams cap=new LinearLayout.LayoutParams(-1,-2);cap.topMargin=dp(8);climate.addView(climateActions,cap);
  Button start=primary("ENCENDER CLIMATIZACIÓN");start.setTextSize(11);start.setLayoutParams(new LinearLayout.LayoutParams(0,dp(50),1));climateActions.addView(start);start.setOnClickListener(v->confirmAction(true));
  Button stop=secondary("DETENER");stop.setTextSize(11);stop.setLayoutParams(new LinearLayout.LayoutParams(0,dp(50),1));LinearLayout.LayoutParams stp=(LinearLayout.LayoutParams)stop.getLayoutParams();stp.leftMargin=dp(8);stop.setLayoutParams(stp);climateActions.addView(stop);stop.setOnClickListener(v->confirmAction(false));
  gap(16);

  // Weekly schedule
  LinearLayout schedule=card();root.addView(schedule);
  LinearLayout sh=row();sh.setGravity(Gravity.CENTER_VERTICAL);schedule.addView(sh);
  TextView cal=text("▦",25,orange,true);sh.addView(cal);
  LinearLayout st=col();st.setPadding(dp(12),0,0,0);sh.addView(st);st.addView(text("PROGRAMACIÓN SEMANAL",16,white,true));st.addView(text("Automatiza el encendido a la hora elegida",12,muted,false));
  TextView explain=text("El móvil enviará la orden a Dacia en los días y hora seleccionados. Requiere Internet y permiso para alarmas exactas.",12,muted,false);LinearLayout.LayoutParams ep=new LinearLayout.LayoutParams(-1,-2);ep.topMargin=dp(12);schedule.addView(explain,ep);
  LinearLayout dayRow=row();dayRow.setGravity(Gravity.CENTER);LinearLayout.LayoutParams drp=new LinearLayout.LayoutParams(-1,-2);drp.topMargin=dp(8);schedule.addView(dayRow,drp);
  String[] dayLabels={"L","M","X","J","V","S","D"};
  for(int i=0;i<7;i++){final int ix=i;CheckBox cb=new CheckBox(this);cb.setText(dayLabels[i]);cb.setTextSize(13);cb.setTextColor(white);cb.setButtonTintList(android.content.res.ColorStateList.valueOf(orange));cb.setChecked(days[i]);cb.setOnCheckedChangeListener((b,c)->days[ix]=c);dayRow.addView(cb,new LinearLayout.LayoutParams(0,-2,1));}
  Button time=secondary(String.format("◷   HORA DE ENCENDIDO   %02d:%02d",hour,minute));schedule.addView(time);time.setOnClickListener(v->new TimePickerDialog(this,(x,h,m)->{hour=h;minute=m;time.setText(String.format("◷   HORA DE ENCENDIDO   %02d:%02d",h,m));},hour,minute,true).show());
  Button save=primary("GUARDAR PROGRAMACIÓN");schedule.addView(save);save.setOnClickListener(v->saveSchedule());
  Button disable=secondary("DESACTIVAR HORARIO");schedule.addView(disable);disable.setOnClickListener(v->{ScheduleStore.disable(this);toast("Programación desactivada");});
  gap(14);
  TextView footer=text("BREYDE SPRING  ·  CONTROL INDEPENDIENTE PARA DACIA SPRING 2022",10,muted,false);footer.setGravity(Gravity.CENTER);footer.setPadding(dp(8),dp(12),dp(8),dp(12));footer.setBackground(solid(Color.rgb(20,28,38),10));root.addView(footer);
  if(api.isLinked())refreshVehicleData();
 }


 private class BatteryRing extends View {
  private final android.graphics.Paint p=new android.graphics.Paint(3);
  private int level=-1;
  BatteryRing(Context c){super(c);setLayerType(View.LAYER_TYPE_SOFTWARE,null);}
  void setLevel(int value){level=value;invalidate();}
  @Override protected void onDraw(android.graphics.Canvas canvas){super.onDraw(canvas);float w=getWidth(),h=getHeight(),cx=w/2,cy=h/2,r=Math.min(w,h)*.42f;p.setStyle(android.graphics.Paint.Style.STROKE);p.setStrokeWidth(dp(7));p.setStrokeCap(android.graphics.Paint.Cap.ROUND);p.setColor(Color.rgb(53,69,81));canvas.drawArc(cx-r,cy-r,cx+r,cy+r,-90,360,false,p);if(level>=0){p.setColor(green);canvas.drawArc(cx-r,cy-r,cx+r,cy+r,-90,360f*Math.max(0,Math.min(100,level))/100f,false,p);}}
 }
\n private LinearLayout card(){LinearLayout l=col();l.setPadding(dp(16),dp(15),dp(16),dp(15));l.setBackground(gradient(new int[]{panel,Color.rgb(22,30,40)},18));return l;}
 private void loadCarImage(ImageView target){
  io.execute(()->{try{
   java.net.URL u=new java.net.URL("https://1.bp.blogspot.com/-rzg-k1rNd24/YYhwvlL26VI/AAAAAAAAev0/f9SsewGwXKEtizA1PnEHRL-7Gb4BkNZ1ACLcBGAsYHQ/s1061/dacia-spring-noir-magma.jpg");
   java.net.HttpURLConnection c=(java.net.HttpURLConnection)u.openConnection();c.setConnectTimeout(12000);c.setReadTimeout(15000);c.setInstanceFollowRedirects(true);
   android.graphics.Bitmap bmp=android.graphics.BitmapFactory.decodeStream(c.getInputStream());c.disconnect();
   if(bmp!=null)runOnUiThread(()->target.setImageBitmap(bmp));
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
