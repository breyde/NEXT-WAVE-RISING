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
 private final int bg=Color.rgb(9,12,17), panel=Color.rgb(21,27,35), panel2=Color.rgb(29,36,45), orange=Color.rgb(255,112,32), white=Color.WHITE, muted=Color.rgb(155,166,179), green=Color.rgb(65,205,135);
 private final boolean[] days={false,true,true,true,true,true,false};
 private int hour=8,minute=0;
 private LinearLayout root,main;
 private TextView status,vehicleName,linkState,batteryValue,batteryRange,batteryCharge,batteryTime,batteryUpdated;
 private RenaultApi api;
 private final ExecutorService io=Executors.newSingleThreadExecutor();
 private EditText emailField,passField,codeField;
 private boolean verifying=false;

 @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);api=new RenaultApi(this);render();askNotifications();}
 private void askNotifications(){if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},8);}

 private void render(){
  ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(bg);
  root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(20),dp(18),dp(20),dp(30));scroll.addView(root);setContentView(scroll);
  LinearLayout top=row();top.setGravity(Gravity.CENTER_VERTICAL);root.addView(top);
  LinearLayout brand=col();top.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
  brand.addView(text("BREYDE",24,orange,true));brand.addView(text("SPRING  ·  VEHICLE CONNECT",10,muted,true));
  TextView settings=text("⚙",25,white,true);settings.setGravity(Gravity.CENTER);top.addView(settings,new LinearLayout.LayoutParams(dp(46),dp(46)));settings.setOnClickListener(v->settingsDialog());
  gap(16);

  LinearLayout hero=col();hero.setPadding(dp(18),dp(17),dp(18),dp(16));hero.setBackground(gradient(new int[]{Color.rgb(35,43,53),Color.rgb(16,21,28)},22));root.addView(hero);
  LinearLayout heroHead=row();heroHead.setGravity(Gravity.CENTER_VERTICAL);hero.addView(heroHead);
  LinearLayout names=col();heroHead.addView(names,new LinearLayout.LayoutParams(0,-2,1));
  names.addView(text("TU DACIA",11,muted,true));
  vehicleName=text(api.isLinked()?"SPRING ELÉCTRICO":"SPRING ELÉCTRICO · 2022",22,white,true);names.addView(vehicleName);
  linkState=text(api.isLinked()?"●  VEHÍCULO VINCULADO":"○  VEHÍCULO SIN VINCULAR",11,api.isLinked()?green:muted,true);heroHead.addView(linkState);
  ImageView car=new ImageView(this);car.setScaleType(ImageView.ScaleType.FIT_CENTER);car.setAdjustViewBounds(true);LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,dp(190));cp.topMargin=dp(5);hero.addView(car,cp);loadCarImage(car);
  status=text(api.isLinked()?api.vehicle():"Conecta tu cuenta My Dacia para controlar el coche.",12,muted,false);hero.addView(status);
  if(!api.isLinked()){Button connect=primary("VINCULAR MI DACIA");hero.addView(connect);connect.setOnClickListener(v->loginDialog());}
  else {TextView connected=text("Conexión guardada en este dispositivo",11,green,false);connected.setPadding(0,dp(5),0,0);hero.addView(connected);}
  gap(20);

  sectionTitle("CLIMATIZACIÓN","Control remoto del habitáculo");
  LinearLayout climate=col();climate.setPadding(dp(16),dp(15),dp(16),dp(15));climate.setBackground(solid(panel,20));root.addView(climate);
  LinearLayout temp=row();temp.setGravity(Gravity.CENTER_VERTICAL);climate.addView(temp);
  TextView snow=text("❄",30,orange,true);temp.addView(snow);LinearLayout tempText=col();tempText.setPadding(dp(12),0,0,0);temp.addView(tempText,new LinearLayout.LayoutParams(0,-2,1));
  tempText.addView(text("PREACONDICIONAMIENTO",10,muted,true));tempText.addView(text("Calefacción y climatización",16,white,true));
  LinearLayout climateActions=row();climate.addView(climateActions);
  Button start=primary("ENCENDER");start.setTextSize(12);start.setLayoutParams(new LinearLayout.LayoutParams(0,dp(52),1));climateActions.addView(start);start.setOnClickListener(v->confirmAction(true));
  Button stop=secondary("DETENER");stop.setTextSize(12);stop.setLayoutParams(new LinearLayout.LayoutParams(0,dp(52),1));LinearLayout.LayoutParams stopParams=(LinearLayout.LayoutParams)stop.getLayoutParams();stopParams.leftMargin=dp(8);stop.setLayoutParams(stopParams);climateActions.addView(stop);stop.setOnClickListener(v->confirmAction(false));
  gap(20);

  sectionTitle("PROGRAMACIÓN SEMANAL","Automatiza el encendido a la hora elegida");
  LinearLayout schedule=col();schedule.setPadding(dp(16),dp(16),dp(16),dp(16));schedule.setBackground(solid(panel,20));root.addView(schedule);
  TextView explain=text("El móvil enviará la orden a Dacia en los días y hora seleccionados. Necesita conexión a Internet y permiso para alarmas exactas.",12,muted,false);schedule.addView(explain);
  gap(10);
  LinearLayout dayRow=row();dayRow.setGravity(Gravity.CENTER);schedule.addView(dayRow);
  String[] labels={"L","M","X","J","V","S","D"};
  for(int i=0;i<7;i++){final int ix=i;CheckBox cb=new CheckBox(this);cb.setText(labels[i]);cb.setTextSize(13);cb.setTextColor(white);cb.setButtonTintList(android.content.res.ColorStateList.valueOf(orange));cb.setChecked(days[i]);cb.setOnCheckedChangeListener((b,c)->days[ix]=c);dayRow.addView(cb,new LinearLayout.LayoutParams(0,-2,1));}
  Button time=secondary(String.format("◷    HORA DE ENCENDIDO   %02d:%02d",hour,minute));schedule.addView(time);time.setOnClickListener(v->new TimePickerDialog(this,(x,h,m)->{hour=h;minute=m;time.setText(String.format("◷    HORA DE ENCENDIDO   %02d:%02d",h,m));},hour,minute,true).show());
  Button save=primary("GUARDAR PROGRAMACIÓN");schedule.addView(save);save.setOnClickListener(v->saveSchedule());
  Button disable=secondary("DESACTIVAR HORARIO");schedule.addView(disable);disable.setOnClickListener(v->{ScheduleStore.disable(this);toast("Programación desactivada");});
  gap(20);
  LinearLayout footer=col();footer.setGravity(Gravity.CENTER);root.addView(footer);footer.addView(text("BREYDE SPRING",11,muted,true));footer.addView(text("Control independiente para Dacia Spring · 2022",10,muted,false));
 }

 private void loadCarImage(ImageView target){
  io.execute(()->{try{
   java.net.URL u=new java.net.URL("https://1.bp.blogspot.com/-rzg-k1rNd24/YYhwvlL26VI/AAAAAAAAev0/f9SsewGwXKEtizA1PnEHRL-7Gb4BkNZ1ACLcBGAsYHQ/s1061/dacia-spring-noir-magma.jpg");
   java.net.HttpURLConnection c=(java.net.HttpURLConnection)u.openConnection();c.setConnectTimeout(12000);c.setReadTimeout(15000);c.setInstanceFollowRedirects(true);
   android.graphics.Bitmap bmp=android.graphics.BitmapFactory.decodeStream(c.getInputStream());c.disconnect();
   if(bmp!=null)runOnUiThread(()->target.setImageBitmap(bmp));
  }catch(Exception ignored){}});
 }
 private void refreshVehicleData(){
  if(!api.isLinked())return;
  batteryUpdated.setText("Consultando datos reales de Dacia…");
  io.execute(()->{try{
   JSONObject data=api.batteryStatus();
   JSONObject a=data.optJSONObject("attributes");if(a==null)a=data;
   int level=a.optInt("batteryLevel",-1),range=a.optInt("batteryAutonomy",-1),remaining=a.optInt("chargingRemainingTime",-1);
   double charging=a.optDouble("chargingStatus",-99);int plug=a.optInt("plugStatus",-1);
   String timestamp=a.optString("timestamp","");
   runOnUiThread(()->{
    batteryValue.setText(level>=0?level+"%":"— %");
    batteryRange.setText(range>=0?"Autonomía estimada: "+range+" km":"Autonomía estimada: no disponible");
    batteryCharge.setText(charging==1.0?"⚡  Cargando":(plug>0?"🔌  Conectado · sin carga":"○  No está cargando"));
    batteryTime.setText(remaining>0?"Tiempo restante: "+(remaining/60)+" h "+(remaining%60)+" min":"Tiempo restante: no disponible");
    batteryUpdated.setText(timestamp.isEmpty()?"Datos recibidos de Dacia":"Última actualización: "+timestamp.replace("T"," ").replace("Z"," UTC"));
   });
  }catch(Exception e){runOnUiThread(()->batteryUpdated.setText("No se pudieron consultar los datos: "+(e.getMessage()==null?"error de conexión":e.getMessage())));}});
 }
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
 private void sectionTitle(String a,String b){root.addView(text(a,17,white,true));root.addView(text(b,12,muted,false));gap(9);}
 private TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);t.setPadding(0,dp(3),0,dp(5));return t;}
 private EditText edit(String hint){EditText e=new EditText(this);e.setSingleLine(true);e.setHint(hint);e.setHintTextColor(muted);e.setTextColor(white);e.setPadding(dp(12),dp(9),dp(12),dp(9));e.setBackground(solid(panel2,12));return e;}
 private Button primary(String s){Button b=new Button(this);b.setText(s);b.setTextColor(Color.WHITE);b.setTextSize(13);b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);b.setAllCaps(false);b.setBackground(solid(orange,14));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(52));p.topMargin=dp(9);b.setLayoutParams(p);return b;}
 private Button secondary(String s){Button b=new Button(this);b.setText(s);b.setTextColor(white);b.setTextSize(12);b.setAllCaps(false);b.setBackground(solid(panel2,14));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(48));p.topMargin=dp(8);b.setLayoutParams(p);return b;}
 private GradientDrawable solid(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
 private GradientDrawable gradient(int[] colors,int radius){GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,colors);d.setCornerRadius(dp(radius));d.setStroke(dp(1),Color.rgb(55,66,79));return d;}
 private void gap(int h){Space s=new Space(this);root.addView(s,new LinearLayout.LayoutParams(1,dp(h)));}
 private int dp(int v){return (int)(v*getResources().getDisplayMetrics().density+.5f);}
 private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
 @Override protected void onDestroy(){super.onDestroy();io.shutdown();}
}