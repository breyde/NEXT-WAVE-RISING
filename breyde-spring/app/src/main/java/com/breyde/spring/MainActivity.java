package com.breyde.spring;

import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.net.Uri;
import android.provider.Settings;
import java.util.concurrent.*;
import org.json.JSONObject;
import org.json.JSONArray;

public class MainActivity extends Activity {
 // DASHBOARD_REFERENCE_STYLE_1_6_0
 private final int bg=Color.rgb(12,17,25), panel=Color.rgb(25,34,45), panel2=Color.rgb(34,44,57), orange=Color.rgb(255,112,32), white=Color.WHITE, muted=Color.rgb(158,172,188), green=Color.rgb(65,210,139);
 private final boolean[] days={false,true,true,true,true,true,false};
 private int hour=8,minute=0,targetTemperature=20;
 private LinearLayout root;
 private TextView status,vehicleName,linkState,batteryValue,batteryRange,batteryCharge,batteryTime,batteryUpdated,climateStatus,batteryTechnical,batterySoh;
 private BatteryRing batteryProgress;
 private BatteryGlyph batteryGlyph;
 private final boolean[] chargeDays={false,true,true,true,true,true,false};
 private int chargeHour=1,chargeMinute=0;
 private final java.util.ArrayList<ChargeEvent> chargeEvents=new java.util.ArrayList<>();
 private RenaultApi api;
 private final ExecutorService io=Executors.newSingleThreadExecutor();
 private boolean refreshing=false;
 private int currentTab=0;
 private TextView vehicleRawData;
 private LinearLayout batteryDetails;
 private LinearLayout vehicleMetrics;
 private TextView heroRange,heroMileage,heroEnergy,heroPlate,heroConsumption,heroGeneral,heroConnection,batteryPlug,batteryFinish,battery80,batteryVehicleId,batteryStatLevel,batteryStatRange,batteryStatFull,batteryStat80;
 private boolean vehicleLoading=false;
 private TextView fanIcon,fanState;
 private android.view.animation.RotateAnimation fanRotation;
 private final Handler climateHandler=new Handler(Looper.getMainLooper());
 private boolean climatePolling=false;
 private final Runnable climatePoll=new Runnable(){public void run(){if(!climatePolling||!api.isLinked())return;io.execute(()->{try{JSONObject hv=api.hvacStatus();JSONObject attrs=nestedAttributes(hv);if(attrs==null)attrs=hv;String state=findStringRecursive(attrs,"hvacStatus","status","climateStatus");boolean on=state.equalsIgnoreCase("on")||state.equalsIgnoreCase("running")||state.equals("1")||state.equalsIgnoreCase("active");runOnUiThread(()->{setFanRunning(on);if(on)climateHandler.postDelayed(climatePoll,5000);else climatePolling=false;});}catch(Exception e){runOnUiThread(()->{if(climatePolling)climateHandler.postDelayed(climatePoll,7000);});}});}};


 @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);api=new RenaultApi(this);loadScheduleSettings();loadChargeSchedule();render();askNotifications();}
 @Override protected void onResume(){super.onResume();if(api!=null&&api.isLinked())refreshVehicleData();}
 private void askNotifications(){if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},8);}

 private void render(){if(currentTab==0)renderHome();else renderSection();}
 private void renderHome(){
  getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
  getWindow().getDecorView().setSystemUiVisibility(0);
  root=col();root.setPadding(dp(14),dp(7),dp(14),dp(8));root.setBackgroundColor(bg);root.setFitsSystemWindows(true);root.setOnApplyWindowInsetsListener((v,insets)->{int b=insets.getSystemWindowInsetBottom();v.setPadding(v.getPaddingLeft(),v.getPaddingTop(),v.getPaddingRight(),dp(8)+b);return insets;});setContentView(root);
  // La referencia comienza directamente con la tarjeta del vehículo: sin una segunda cabecera encima.
  ScrollView scroll=new ScrollView(this);scroll.setFillViewport(false);scroll.setClipToPadding(false);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout content=col();content.setPadding(0,dp(5),0,dp(12));scroll.addView(content);
  LinearLayout hero=col();hero.setPadding(dp(20),dp(17),dp(20),dp(16));GradientDrawable heroSurface=gradient(new int[]{Color.rgb(17,34,47),Color.rgb(10,20,31),Color.rgb(13,28,40)},24);heroSurface.setStroke(dp(1),Color.rgb(56,91,108));hero.setBackground(heroSurface);content.addView(hero,new LinearLayout.LayoutParams(-1,-2));
  LinearLayout heroTop=row();heroTop.setGravity(Gravity.CENTER_VERTICAL);hero.addView(heroTop,new LinearLayout.LayoutParams(-1,dp(54)));
  LinearLayout heroBrand=col();heroTop.addView(heroBrand,new LinearLayout.LayoutParams(0,-2,1));heroBrand.addView(text("DACIA SPRING",22,white,true));heroBrand.addView(text("⚡  SPRING ELECTRIC",12,muted,false));
  TextView heroRomi=text(getVehicleDisplayName().toUpperCase(java.util.Locale.ROOT),15,white,true);heroRomi.setGravity(Gravity.CENTER);heroRomi.setPadding(dp(16),dp(7),dp(16),dp(7));GradientDrawable heroRomiBg=solid(Color.rgb(13,49,60),22);heroRomiBg.setStroke(dp(1),Color.rgb(63,190,204));heroRomi.setBackground(heroRomiBg);heroTop.addView(heroRomi);heroRomi.setOnClickListener(v->editVehicleIdentity());
  FrameLayout carStage=new FrameLayout(this);LinearLayout.LayoutParams stageParams=new LinearLayout.LayoutParams(-1,dp(250));stageParams.topMargin=dp(2);hero.addView(carStage,stageParams);
  View platform=new View(this){private final android.graphics.Paint p=new android.graphics.Paint(3);protected void onDraw(android.graphics.Canvas c){super.onDraw(c);float w=getWidth(),h=getHeight();p.setStyle(android.graphics.Paint.Style.STROKE);p.setStrokeWidth(dp(2));p.setColor(Color.argb(70,65,190,211));c.drawOval(dp(7),h*.56f,w-dp(7),h*.96f,p);p.setStrokeWidth(dp(4));p.setColor(Color.rgb(52,211,224));p.setShadowLayer(dp(15),0,0,Color.rgb(22,187,218));c.drawOval(dp(18),h*.61f,w-dp(18),h*.90f,p);p.clearShadowLayer();p.setStrokeWidth(dp(1));p.setColor(Color.argb(190,92,226,235));c.drawOval(dp(31),h*.66f,w-dp(31),h*.86f,p);p.setColor(Color.argb(100,67,180,205));c.drawOval(dp(48),h*.70f,w-dp(48),h*.83f,p);p.setStrokeWidth(dp(1));for(int i=0;i<42;i++){double a=Math.PI*2*i/42.0;float cx=w/2f,cy=h*.76f,rx=w*.43f,ry=h*.18f;float x=(float)(cx+Math.cos(a)*rx),y=(float)(cy+Math.sin(a)*ry);float x2=(float)(cx+Math.cos(a)*(rx-dp(i%3==0?9:4))),y2=(float)(cy+Math.sin(a)*(ry-dp(i%3==0?9:4)));p.setColor(Color.argb(i%3==0?155:65,112,219,226));c.drawLine(x,y,x2,y2,p);}p.setStyle(android.graphics.Paint.Style.FILL);p.setColor(Color.argb(65,24,181,201));c.drawOval(dp(50),h*.72f,w-dp(50),h*.82f,p);}};carStage.addView(platform,new FrameLayout.LayoutParams(-1,-1));
  View hud=new View(this){private final android.graphics.Paint p=new android.graphics.Paint(3);protected void onDraw(android.graphics.Canvas c){float w=getWidth(),h=getHeight();p.setColor(Color.argb(95,72,194,215));p.setStrokeWidth(dp(1));p.setStyle(android.graphics.Paint.Style.STROKE);c.drawLine(dp(5),h*.20f,dp(5),h*.52f,p);c.drawLine(w-dp(5),h*.20f,w-dp(5),h*.52f,p);for(int i=0;i<4;i++){float y=h*(.24f+i*.065f);c.drawLine(dp(5),y,dp(27+i*5),y,p);c.drawLine(w-dp(5),y,w-dp(27+i*5),y,p);}p.setStyle(android.graphics.Paint.Style.FILL);p.setColor(Color.argb(160,77,214,228));c.drawCircle(dp(5),h*.36f,dp(2),p);c.drawCircle(w-dp(5),h*.36f,dp(2),p);}};carStage.addView(hud,new FrameLayout.LayoutParams(-1,-1));
  ImageView car=new ImageView(this);car.setScaleType(ImageView.ScaleType.FIT_CENTER);car.setBackgroundColor(Color.TRANSPARENT);car.setElevation(0);FrameLayout.LayoutParams carParams=new FrameLayout.LayoutParams(-1,dp(206),Gravity.CENTER);carParams.bottomMargin=dp(12);carStage.addView(car,carParams);loadCarImage(car);
  vehicleName=text("SPRING",10,Color.rgb(18,30,40),true);vehicleName.setGravity(Gravity.CENTER);vehicleName.setPadding(dp(16),dp(3),dp(16),dp(3));vehicleName.setBackground(solid(Color.rgb(238,242,245),4));FrameLayout.LayoutParams namePlateParams=new FrameLayout.LayoutParams(-2,dp(24),Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);namePlateParams.bottomMargin=dp(22);carStage.addView(vehicleName,namePlateParams);
  LinearLayout quick=row();quick.setGravity(Gravity.CENTER_VERTICAL);quick.setPadding(0,dp(9),0,dp(5));hero.addView(quick,new LinearLayout.LayoutParams(-1,-2));
  heroRange=text("— km",18,white,true);heroMileage=text("—",18,white,true);heroEnergy=text("—",18,white,true);heroConsumption=text("—",18,white,true);heroGeneral=text(api.isLinked()?"Conectado":"Sin conexión",16,white,true);
  quick.addView(metricCell("ϟ","AUTONOMÍA",heroRange),new LinearLayout.LayoutParams(0,-2,1));quick.addView(metricCell("▣","CONSUMO",heroConsumption),new LinearLayout.LayoutParams(0,-2,1));quick.addView(metricCell("▣","ESTADO GENERAL",heroGeneral),new LinearLayout.LayoutParams(0,-2,1));
  View line=new View(this);line.setBackgroundColor(Color.rgb(54,73,88));LinearLayout.LayoutParams linep=new LinearLayout.LayoutParams(-1,dp(1));linep.topMargin=dp(8);hero.addView(line,linep);
  LinearLayout connection=row();connection.setGravity(Gravity.CENTER_VERTICAL);connection.setPadding(0,dp(9),0,dp(3));hero.addView(connection);
  heroConnection=text(api.isLinked()?"Conexión: guardada · En línea":"Conexión: sin vincular",12,api.isLinked()?green:muted,true);connection.addView(heroConnection,new LinearLayout.LayoutParams(-1,-2,1));
  status=text(api.isLinked()?"Conexión guardada en este dispositivo":"Vincula tu cuenta My Dacia",11,muted,false);status.setGravity(Gravity.CENTER);status.setPadding(0,dp(8),0,0);hero.addView(status);
  if(!api.isLinked()){TextView connect=text("VINCULAR MI DACIA  +",10,orange,true);hero.addView(connect);connect.setOnClickListener(v->loginDialog());}
  gapIn(content,8);
  LinearLayout battery=card();battery.setPadding(dp(17),dp(15),dp(17),dp(14));battery.setBackground(gradient(new int[]{Color.rgb(23,35,48),Color.rgb(15,24,35)},22));content.addView(battery,new LinearLayout.LayoutParams(-1,-2));
  LinearLayout bh=row();bh.setGravity(Gravity.CENTER_VERTICAL);battery.addView(bh,new LinearLayout.LayoutParams(-1,dp(34)));
  bh.addView(text("ESTADO DE CARGA",18,muted,true),new LinearLayout.LayoutParams(0,-2,1));
  TextView refresh=text("↻ ACTUALIZAR",13,orange,true);bh.addView(refresh);refresh.setOnClickListener(v->refreshVehicleData());
  LinearLayout bm=row();bm.setGravity(Gravity.CENTER_VERTICAL);LinearLayout.LayoutParams bmp=new LinearLayout.LayoutParams(-1,-2);bmp.topMargin=dp(8);battery.addView(bm,bmp);
  FrameLayout ring=new FrameLayout(this);LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(dp(132),dp(132));rp.rightMargin=dp(15);bm.addView(ring,rp);
  batteryProgress=new BatteryRing(this);ring.addView(batteryProgress,new FrameLayout.LayoutParams(dp(124),dp(124),Gravity.CENTER));
  batteryValue=text("—%",31,white,true);batteryValue.setGravity(Gravity.CENTER);ring.addView(batteryValue,new FrameLayout.LayoutParams(-1,-1));
  LinearLayout bi=col();bi.setGravity(Gravity.CENTER_VERTICAL);bm.addView(bi,new LinearLayout.LayoutParams(0,-2,1));
  batteryCharge=text("ESTADO PENDIENTE",15,green,true);bi.addView(batteryCharge);
  batteryPlug=text("Enchufe: pendiente",13,muted,false);bi.addView(batteryPlug);
  batteryTime=text("—",15,white,true);LinearLayout timeRow=row();timeRow.setGravity(Gravity.CENTER_VERTICAL);timeRow.setPadding(0,dp(8),0,0);bi.addView(timeRow);timeRow.addView(text("◷  ",17,muted,true));timeRow.addView(batteryTime);
  batteryFinish=text("Fin estimado · —",13,muted,false);bi.addView(batteryFinish);
  battery80=text("ϟ  Estimado al 80%: —",14,white,true);LinearLayout.LayoutParams b80p=new LinearLayout.LayoutParams(-1,-2);b80p.topMargin=dp(8);battery.addView(battery80,b80p);
  View sep=new View(this);sep.setBackgroundColor(Color.rgb(57,75,91));LinearLayout.LayoutParams sepP=new LinearLayout.LayoutParams(-1,dp(1));sepP.topMargin=dp(14);sepP.bottomMargin=dp(10);battery.addView(sep,sepP);
  LinearLayout stats=row();battery.addView(stats);
  LinearLayout statA=col();stats.addView(statA,new LinearLayout.LayoutParams(0,-2,1));statA.addView(text("▣  Nivel actual",11,muted,false));batteryStatLevel=text("—",12,white,true);statA.addView(batteryStatLevel);statA.addView(text("◷  Tiempo total (100%)",11,muted,false));batteryStatFull=text("—",12,white,true);statA.addView(batteryStatFull);
  LinearLayout statB=col();stats.addView(statB,new LinearLayout.LayoutParams(0,-2,1));statB.addView(text("⌁  Autonomía",11,muted,false));batteryStatRange=text("—",12,white,true);statB.addView(batteryStatRange);statB.addView(text("ϟ  Tiempo al 80%",11,muted,false));batteryStat80=text("—",12,white,true);statB.addView(batteryStat80);
  batteryRange=batteryStatRange;
  batteryUpdated=text(api.isLinked()?"Consultando datos reales de Dacia…":"Vincula el coche para consultar datos",10,muted,false);LinearLayout.LayoutParams updP=new LinearLayout.LayoutParams(-1,-2);updP.topMargin=dp(10);battery.addView(batteryUpdated);
  batteryVehicleId=text("ID: "+(getVehiclePlate().isEmpty()?"Matrícula no configurada":getVehiclePlate()),10,muted,false);batteryVehicleId.setGravity(Gravity.RIGHT);batteryVehicleId.setOnClickListener(v->editVehiclePlate());battery.addView(batteryVehicleId);
  batteryDetails=col();batteryDetails.setPadding(0,dp(6),0,dp(2));battery.addView(batteryDetails);batterySoh=text("SALUD DE BATERÍA · SOH: "+getDataActSoh(),10,muted,false);battery.addView(batterySoh);
  gapIn(content,8);
  LinearLayout climate=card();climate.setPadding(dp(13),dp(9),dp(13),dp(9));content.addView(climate);
  LinearLayout ch=row();ch.setGravity(Gravity.CENTER_VERTICAL);climate.addView(ch);
  LinearLayout fanBadge=col();fanBadge.setGravity(Gravity.CENTER);fanBadge.setPadding(dp(8),dp(4),dp(8),dp(4));fanBadge.setBackground(solid(panel2,10));ch.addView(fanBadge);fanIcon=text("✥",25,Color.rgb(130,190,235),true);fanIcon.setGravity(Gravity.CENTER);fanBadge.addView(fanIcon,new LinearLayout.LayoutParams(dp(34),dp(30)));fanState=text("APAGADO",8,muted,true);fanBadge.addView(fanState);
  LinearLayout ct=col();ct.setPadding(dp(10),0,0,0);ch.addView(ct);ct.addView(text("CLIMATIZACIÓN",15,white,true));ct.addView(text("Control remoto del habitáculo",11,muted,false));
  climateStatus=text("Estado actual: consulta pendiente",10,muted,false);climate.addView(climateStatus);
  Button homeTemp=secondary("TEMPERATURA OBJETIVO · "+targetTemperature+" °C");homeTemp.setTextSize(10);climate.addView(homeTemp);homeTemp.setOnClickListener(v->temperatureDialog());
  LinearLayout ca=row();LinearLayout.LayoutParams cap=new LinearLayout.LayoutParams(-1,dp(44));cap.topMargin=dp(4);climate.addView(ca,cap);
  Button start=primary("ENCENDER CLIMATIZACIÓN");start.setTextSize(10);start.setPadding(0,0,0,0);start.setLayoutParams(new LinearLayout.LayoutParams(0,dp(44),1));ca.addView(start);start.setOnClickListener(v->confirmAction(true));
  Button stop=secondary("DETENER CLIMATIZACIÓN");stop.setTextSize(10);stop.setPadding(0,0,0,0);LinearLayout.LayoutParams slp=new LinearLayout.LayoutParams(0,dp(44),1);slp.leftMargin=dp(7);stop.setLayoutParams(slp);ca.addView(stop);stop.setOnClickListener(v->confirmAction(false));
  gapIn(content,8);
  LinearLayout schedule=card();schedule.setPadding(dp(13),dp(10),dp(13),dp(10));content.addView(schedule);
  LinearLayout sh=row();sh.setGravity(Gravity.CENTER_VERTICAL);schedule.addView(sh);
  TextView cal=text("▦",21,orange,true);sh.addView(cal);
  LinearLayout st=col();st.setPadding(dp(9),0,0,0);sh.addView(st);st.addView(text("PROGRAMACIÓN SEMANAL",14,white,true));st.addView(text("Automatiza el encendido a la hora elegida",10,muted,false));
  TextView explanation=text("El móvil enviará la orden a Dacia en los días y hora seleccionados.",9,muted,false);explanation.setPadding(0,dp(5),0,dp(2));schedule.addView(explanation);
  boolean climateEnabledHome=ScheduleStore.isEnabled(this);
  Button climateMasterHome=secondary(climateEnabledHome?"● PROGRAMACIÓN ACTIVADA · APAGAR":"● PROGRAMACIÓN DESACTIVADA · ACTIVAR");
  climateMasterHome.setTextColor(white);climateMasterHome.setBackground(solid(climateEnabledHome?Color.rgb(24,125,78):Color.rgb(170,42,48),14));schedule.addView(climateMasterHome);
  climateMasterHome.setOnClickListener(v->{if(ScheduleStore.isEnabled(this)){ScheduleStore.disable(this);HistoryStore.add(this,"CLIMATIZACIÓN","Programación desactivada y alarmas canceladas.");}else{ScheduleStore.enable(this);HistoryStore.add(this,"CLIMATIZACIÓN","Programación activada; configura y guarda para crear horarios.");}render();});
  LinearLayout dayRow=row();dayRow.setGravity(Gravity.CENTER);schedule.addView(dayRow);
  String[] dayLabels={"L","M","X","J","V","S","D"};
  for(int i=0;i<7;i++){final int ix=i;CheckBox cb=new CheckBox(this);cb.setText(dayLabels[i]);cb.setTextSize(11);cb.setTextColor(white);cb.setMinHeight(dp(34));cb.setButtonTintList(android.content.res.ColorStateList.valueOf(orange));cb.setChecked(days[i]);cb.setEnabled(climateEnabledHome);cb.setOnCheckedChangeListener((b,v)->days[ix]=v);dayRow.addView(cb,new LinearLayout.LayoutParams(0,dp(38),1));}
  Button time=secondary(String.format("◷  HORA DE ENCENDIDO   %02d:%02d",hour,minute));time.setTextSize(11);time.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(42)));schedule.addView(time);time.setEnabled(climateEnabledHome);time.setOnClickListener(v->new TimePickerDialog(this,(x,h,m)->{hour=h;minute=m;time.setText(String.format("◷  HORA DE ENCENDIDO   %02d:%02d",h,m));},hour,minute,true).show());
  LinearLayout sa=row();LinearLayout.LayoutParams sap=new LinearLayout.LayoutParams(-1,dp(44));sap.topMargin=dp(5);schedule.addView(sa,sap);
  Button save=primary("GUARDAR PROGRAMACIÓN");save.setTextSize(10);save.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(44)));sa.addView(save);save.setEnabled(climateEnabledHome);save.setOnClickListener(v->saveSchedule());
  LinearLayout footer=col();footer.setGravity(Gravity.CENTER);footer.setPadding(0,dp(10),0,dp(4));content.addView(footer);footer.addView(text("BREYDE SPRING · Control independiente para Dacia Spring 2022",9,muted,false));
   footer.addView(text("v"+BuildConfig.VERSION_NAME+"  ·  BUILD "+BuildConfig.VERSION_CODE,9,orange,true));
  addNav();
  if(api.isLinked()){refreshVehicleData();refreshClimateInitial();}
 }
 private void addNav(){
  HorizontalScrollView navScroll=new HorizontalScrollView(this);navScroll.setHorizontalScrollBarEnabled(false);navScroll.setFillViewport(false);navScroll.setBackground(solid(Color.rgb(17,25,35),14));LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(-1,dp(58));np.topMargin=dp(5);root.addView(navScroll,np);navScroll.setElevation(dp(8));
  LinearLayout nav=row();nav.setGravity(Gravity.CENTER_VERTICAL);navScroll.addView(nav,new HorizontalScrollView.LayoutParams(-2,-1));
  String[] icons={"⌂","🔋","❄","🚘","📍","☷","♙","▤","✦","🚗"};String[] names={"INICIO","BATERÍA","CLIMA","COCHE","MAPA","HIST.","CUENTA","CONTR.","DATOS","MI DACIA"};int[] tabs={0,1,2,3,7,6,5,8,9,10};
  for(int i=0;i<tabs.length;i++){final int ix=tabs[i];LinearLayout cell=col();cell.setGravity(Gravity.CENTER);nav.addView(cell,new LinearLayout.LayoutParams(dp(72),-1));TextView ico=text(icons[i],19,ix==currentTab?orange:muted,true);ico.setGravity(Gravity.CENTER);cell.addView(ico);TextView label=text(names[i],8,ix==currentTab?orange:muted,true);label.setGravity(Gravity.CENTER);cell.addView(label);cell.setOnClickListener(v->{currentTab=ix;render();});}
  if(currentTab==10)navScroll.post(()->navScroll.fullScroll(View.FOCUS_RIGHT));
 }
 private void renderSection(){
  getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);getWindow().getDecorView().setSystemUiVisibility(0);
  root=col();root.setPadding(dp(14),dp(8),dp(14),dp(8));root.setBackgroundColor(bg);root.setFitsSystemWindows(true);root.setOnApplyWindowInsetsListener((v,insets)->{int b=insets.getSystemWindowInsetBottom();v.setPadding(v.getPaddingLeft(),v.getPaddingTop(),v.getPaddingRight(),dp(8)+b);return insets;});setContentView(root);
  LinearLayout head=row();head.setGravity(Gravity.CENTER_VERTICAL);root.addView(head,new LinearLayout.LayoutParams(-1,dp(52)));
  LinearLayout titles=col();head.addView(titles,new LinearLayout.LayoutParams(0,-2,1));
  titles.addView(text("BREYDE SPRING",10,orange,true));
   titles.addView(text("VERSIÓN "+BuildConfig.VERSION_NAME+" · COMPILACIÓN "+BuildConfig.VERSION_CODE,9,muted,true));
  String[] pageNames={"INICIO","BATERÍA Y CARGA","CLIMATIZACIÓN","VEHÍCULO","MEDIA NAV","CUENTA","HISTORIAL","MAPA","CONTRATOS Y GARANTÍAS","DATOS Y SERVICIOS","MI DACIA"};
  titles.addView(text(pageNames[currentTab],21,white,true));
  TextView state=text(api.isLinked()?"● CONECTADO":"○ SIN VINCULAR",9,api.isLinked()?green:muted,true);head.addView(state);
  ScrollView scroll=new ScrollView(this);scroll.setFillViewport(false);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout body=col();body.setPadding(0,dp(5),0,dp(8));scroll.addView(body);
  if(currentTab==1)energyPage(body);
  else if(currentTab==2)climatePage(body);
  else if(currentTab==3)vehiclePage(body);
  else if(currentTab==4)mediaPage(body);
  else if(currentTab==5)accountPage(body);
  else if(currentTab==6)historyPage(body);
  else if(currentTab==7)mapPage(body);
  else if(currentTab==8)contractsPage(body);
  else if(currentTab==9)dataServicesPage(body);
  else if(currentTab==10)myDaciaPage(body);
  addNav();
 }
 private static class ChargeEvent { boolean[] days={false,true,true,true,true,true,false}; int hour=1,minute=0; boolean start=true; }
 private void energyPage(LinearLayout body){
  sectionCard(body,"BATERÍA Y CARGA","Datos reales recibidos de Kamereon · Dacia Spring 2022");
  LinearLayout state=card();body.addView(state);
  state.addView(text("🔋 NIVEL DE BATERÍA",12,muted,true));state.addView(text(batteryValue==null?"—":batteryValue.getText().toString(),32,white,true));
  state.addView(text("🚗 AUTONOMÍA ESTIMADA",11,muted,true));state.addView(text(batteryRange==null?"No disponible":batteryRange.getText().toString(),18,white,true));
  state.addView(text("⚡ ESTADO DE CARGA",11,muted,true));state.addView(text(batteryCharge==null?"Sin consultar":batteryCharge.getText().toString(),14,orange,true));
  state.addView(text("⏱ TIEMPO RESTANTE",11,muted,true));state.addView(text(batteryTime==null?"—":batteryTime.getText().toString(),14,white,true));
  state.addView(text("🩺 SALUD DE BATERÍA · SOH",11,muted,true));batterySoh=text(getDataActSoh(),15,white,true);state.addView(batterySoh);Button importData=secondary("IMPORTAR JSON DATA ACT DE DACIA");state.addView(importData);importData.setOnClickListener(v->openDataActFile());state.addView(text("Selecciona el JSON descargado desde tu solicitud Data Act de Dacia. Se extraerá el SOH si está incluido.",10,muted,false));
  Button refresh=secondary("↻ ACTUALIZAR DATOS");state.addView(refresh);refresh.setOnClickListener(v->refreshVehicleData());
  sectionCard(body,"INFORMACIÓN TÉCNICA DISPONIBLE","Se muestran campos si Dacia los devuelve; los no soportados quedan identificados.");
  LinearLayout extra=card();body.addView(extra);extra.addView(text("🔌 Cable conectado · estado del conector",12,white,true));extra.addView(text("Se interpreta plugStatus 0 como desconectado; 1 o 3 como conectado/estado intermedio.",10,muted,false));
  extra.addView(text("🔋 Voltaje · temperatura · potencia instantánea",12,white,true));extra.addView(text("No aparecen en la respuesta battery-status recibida. No se inventarán ni se estimarán como lecturas reales.",10,muted,false));
  extra.addView(text("🕒 Última actualización",12,white,true));extra.addView(text(batteryUpdated==null?"Pendiente":batteryUpdated.getText().toString(),10,muted,false));
  sectionCard(body,"CONTROL MANUAL","Las órdenes se envían a Dacia y se muestra la respuesta real del servidor.");
  LinearLayout controls=card();body.addView(controls);Button start=primary("▶ INICIAR / REANUDAR CARGA");controls.addView(start);start.setOnClickListener(v->confirmChargeAction(true));Button stop=secondary("Ⅱ DETENER / PAUSAR CARGA");controls.addView(stop);stop.setOnClickListener(v->confirmChargeAction(false));
  sectionCard(body,"PROGRAMADOR SEMANAL MULTI-HORARIO","Añade tantos inicios y pausas diarios como necesites. Cada evento puede repetirse en varios días.");
  LinearLayout schedule=card();body.addView(schedule);boolean chargeEnabled=ChargeScheduleStore.enabled(this);
  Button chargeMaster=secondary(chargeEnabled?"● PROGRAMACIÓN DE CARGA ACTIVADA · APAGAR":"● PROGRAMACIÓN DE CARGA DESACTIVADA · ACTIVAR");
  chargeMaster.setTextColor(white);chargeMaster.setBackground(solid(chargeEnabled?Color.rgb(24,125,78):Color.rgb(170,42,48),14));schedule.addView(chargeMaster);
  chargeMaster.setOnClickListener(v->{if(ChargeScheduleStore.enabled(this)){ChargeScheduleStore.disable(this);HistoryStore.add(this,"CARGA","Programación de carga desactivada y alarmas canceladas.");}else{ChargeScheduleStore.enable(this);HistoryStore.add(this,"CARGA","Programación de carga activada.");}render();});
  LinearLayout eventList=col();schedule.addView(eventList);
  if(chargeEvents.isEmpty()){ChargeEvent first=new ChargeEvent();chargeEvents.add(first);}
  for(int n=0;n<chargeEvents.size();n++){final ChargeEvent ev=chargeEvents.get(n);LinearLayout item=card();eventList.addView(item);LinearLayout top=row();top.setGravity(Gravity.CENTER_VERTICAL);item.addView(top);Button action=secondary(ev.start?"▶ INICIAR CARGA":"Ⅱ PAUSAR CARGA");top.addView(action,new LinearLayout.LayoutParams(0,dp(42),1));action.setEnabled(chargeEnabled);action.setOnClickListener(v->{ev.start=!ev.start;action.setText(ev.start?"▶ INICIAR CARGA":"Ⅱ PAUSAR CARGA");});Button clock=secondary(String.format("%02d:%02d",ev.hour,ev.minute));LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(dp(95),dp(42));cp.leftMargin=dp(6);top.addView(clock,cp);clock.setEnabled(chargeEnabled);clock.setOnClickListener(v->new TimePickerDialog(this,(x,h,m)->{ev.hour=h;ev.minute=m;clock.setText(String.format("%02d:%02d",h,m));},ev.hour,ev.minute,true).show());Button remove=secondary("✕");LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(dp(46),dp(42));rp.leftMargin=dp(5);top.addView(remove,rp);remove.setEnabled(chargeEnabled);remove.setOnClickListener(v->{chargeEvents.remove(ev);render();});LinearLayout ds=row();item.addView(ds);String[] labels={"L","M","X","J","V","S","D"};for(int j=0;j<7;j++){final int ix=j;CheckBox cb=new CheckBox(this);cb.setText(labels[j]);cb.setTextSize(10);cb.setTextColor(white);cb.setButtonTintList(android.content.res.ColorStateList.valueOf(orange));cb.setChecked(ev.days[j]);cb.setEnabled(chargeEnabled);cb.setOnCheckedChangeListener((b,val)->ev.days[ix]=val);ds.addView(cb,new LinearLayout.LayoutParams(0,dp(38),1));}}
  Button add=secondary("+ AÑADIR HORA DE INICIO / PAUSA");schedule.addView(add);add.setEnabled(chargeEnabled&&chargeEvents.size()<10);add.setOnClickListener(v->{if(chargeEvents.size()>=10){toast("Máximo 10 horarios por programación.");return;}chargeEvents.add(new ChargeEvent());render();});
  Button save=primary("GUARDAR TODA LA SEMANA");schedule.addView(save);save.setEnabled(chargeEnabled);save.setOnClickListener(v->saveMultiChargeSchedule());
  schedule.addView(text(chargeEnabled?"La programación se ejecuta en este móvil y requiere conexión y permiso de alarmas.":"Programación apagada: todas las alarmas están canceladas y las casillas están bloqueadas.",10,muted,false));
  schedule.addView(text("La programación se ejecuta en este móvil. Debe permanecer encendido, con conexión a Internet, permiso de alarmas y sin restricciones de batería. Las órdenes pueden fallar si el coche no está enchufado o Dacia no acepta el comando.",10,muted,false));
 }
 private void loadChargeSchedule(){chargeEvents.clear();org.json.JSONArray a=ChargeScheduleStore.getEvents(this);for(int i=0;i<a.length();i++){org.json.JSONObject o=a.optJSONObject(i);if(o==null)continue;ChargeEvent e=new ChargeEvent();e.start="start".equals(o.optString("action"));e.hour=o.optInt("hour",1);e.minute=o.optInt("minute",0);String[] ds=o.optString("days","").split(",");for(String d:ds)try{int x=Integer.parseInt(d);if(x>=0&&x<7)e.days[x]=true;}catch(Exception ignored){}chargeEvents.add(e);}}
 private void saveMultiChargeSchedule(){if(!api.isLinked()){loginDialog();return;}if(chargeEvents.isEmpty()){toast("Añade al menos un evento.");return;}try{org.json.JSONArray arr=new org.json.JSONArray();for(ChargeEvent e:chargeEvents){StringBuilder ds=new StringBuilder();for(int i=0;i<7;i++)if(e.days[i]){if(ds.length()>0)ds.append(",");ds.append(i);}if(ds.length()==0)throw new Exception("Cada horario debe tener al menos un día seleccionado.");org.json.JSONObject o=new org.json.JSONObject();o.put("days",ds.toString());o.put("hour",e.hour);o.put("minute",e.minute);o.put("action",e.start?"start":"stop");arr.put(o);}if(Build.VERSION.SDK_INT>=31){AlarmManager am=(AlarmManager)getSystemService(ALARM_SERVICE);if(!am.canScheduleExactAlarms()){startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));toast("Autoriza las alarmas exactas y vuelve a guardar.");return;}}ChargeScheduleStore.save(this,arr);HistoryStore.add(this,"CARGA","Programación semanal guardada · "+arr.length()+" eventos");toast("Programación semanal guardada.");}catch(Exception e){toast(e.getMessage());}}
 private void climatePage(LinearLayout body){
  sectionCard(body,"CONTROL REMOTO DEL HABITÁCULO","Órdenes reales enviadas a Dacia");
  LinearLayout c=card();body.addView(c);c.addView(text("CLIMATIZACIÓN",16,white,true));c.addView(text("Puedes encender o detener la climatización de forma remota.",11,muted,false));
  Button start=primary("ENCENDER CLIMATIZACIÓN");c.addView(start);start.setOnClickListener(v->confirmAction(true));
  Button stop=secondary("DETENER CLIMATIZACIÓN");c.addView(stop);stop.setOnClickListener(v->confirmAction(false));
  Button temp=secondary("TEMPERATURA OBJETIVO · "+targetTemperature+" °C");c.addView(temp);temp.setOnClickListener(v->temperatureDialog());
  sectionCard(body,"PROGRAMACIÓN SEMANAL","Automatización de encendido guardada en el dispositivo");
  LinearLayout s=card();body.addView(s);boolean climateEnabled=ScheduleStore.isEnabled(this);
  Button climateMaster=secondary(climateEnabled?"● PROGRAMACIÓN ACTIVADA · APAGAR":"● PROGRAMACIÓN DESACTIVADA · ACTIVAR");
  climateMaster.setTextColor(white);climateMaster.setBackground(solid(climateEnabled?Color.rgb(24,125,78):Color.rgb(170,42,48),14));s.addView(climateMaster);
  climateMaster.setOnClickListener(v->{if(ScheduleStore.isEnabled(this)){ScheduleStore.disable(this);HistoryStore.add(this,"PROGRAMACIÓN","Programación del climatizador desactivada y alarmas canceladas.");}else{ScheduleStore.enable(this);HistoryStore.add(this,"PROGRAMACIÓN","Programación del climatizador activada.");}render();});
  String[] ds={"L","M","X","J","V","S","D"};LinearLayout daysRow=row();s.addView(daysRow);
  for(int i=0;i<7;i++){final int ix=i;CheckBox cb=new CheckBox(this);cb.setText(ds[i]);cb.setTextColor(white);cb.setTextSize(11);cb.setButtonTintList(android.content.res.ColorStateList.valueOf(orange));cb.setChecked(days[ix]);cb.setEnabled(climateEnabled);cb.setOnCheckedChangeListener((b,v)->days[ix]=v);daysRow.addView(cb,new LinearLayout.LayoutParams(0,dp(42),1));}
  Button time=secondary(String.format("HORA DE ENCENDIDO · %02d:%02d",hour,minute));s.addView(time);time.setEnabled(climateEnabled);time.setOnClickListener(v->new TimePickerDialog(this,(x,h,m)->{hour=h;minute=m;time.setText(String.format("HORA DE ENCENDIDO · %02d:%02d",h,m));},hour,minute,true).show());
  Button save=primary("GUARDAR PROGRAMACIÓN");s.addView(save);save.setEnabled(climateEnabled);save.setOnClickListener(v->saveSchedule());
  s.addView(text(climateEnabled?"La programación necesita conexión y permiso de alarmas exactas.":"Programación apagada: no hay alarmas activas y las casillas están bloqueadas.",10,muted,false));
 }

 private void vehiclePage(LinearLayout body){
  sectionCard(body,"ESTADO REAL DEL VEHÍCULO","Datos devueltos por los servicios conectados de Dacia");
  body.addView(infoCard("🚘  Vehículo",api.isLinked()?api.vehicle():"No vinculado"));
  if(!api.isLinked()){body.addView(infoCard("Cuenta My Dacia","Vincula la cuenta desde Cuenta para consultar el vehículo."));return;}
  Button refresh=primary("↻  CONSULTAR TODOS LOS DATOS");body.addView(refresh);refresh.setOnClickListener(v->refreshVehiclePanel());
  vehicleMetrics=col();body.addView(vehicleMetrics);
  sectionCard(body,"COMPATIBILIDAD DE MANDOS","Claxon y luces remotos no están disponibles para este Spring 2022 en los servicios conectados confirmados. No se muestran como controles funcionales.");
  refreshVehiclePanel();
 }
 private void addVehicleCard(String icon,String title,String value,String detail){
  LinearLayout card=card();LinearLayout row=row();row.setGravity(Gravity.CENTER_VERTICAL);card.addView(row);TextView symbol=text(icon,23,orange,true);symbol.setPadding(0,0,dp(12),0);row.addView(symbol);LinearLayout info=col();row.addView(info,new LinearLayout.LayoutParams(0,-2,1));info.addView(text(title,12,white,true));info.addView(text(value,15,white,true));if(detail!=null&&!detail.isEmpty())info.addView(text(detail,10,muted,false));vehicleMetrics.addView(card);
 }
 private JSONObject nestedAttributes(JSONObject envelope){if(envelope==null)return null;JSONObject data=envelope.optJSONObject("data");if(data!=null){JSONObject a=data.optJSONObject("attributes");if(a!=null)return a;}return envelope.optJSONObject("attributes");}
 private void refreshVehiclePanel(){
  if(!api.isLinked()||vehicleLoading)return;vehicleLoading=true;
  if(vehicleMetrics!=null){vehicleMetrics.removeAllViews();vehicleMetrics.addView(infoCard("⏳  Consultando servicios","Batería, cabina, ubicación, cerraduras y neumáticos…"));}
  io.execute(()->{
   try{JSONObject snapshot=api.vehicleSnapshot();runOnUiThread(()->{
    if(vehicleMetrics!=null){vehicleMetrics.removeAllViews();
     JSONObject battery=snapshot.optJSONObject("batteryStatus");JSONObject batteryResponse=battery==null?null:battery.optJSONObject("response");JSONObject ba=nestedAttributes(batteryResponse);
     if(ba!=null){int level=firstInt(ba,"batteryLevel"),range=firstInt(ba,"batteryAutonomy"),plug=firstInt(ba,"plugStatus");double cs=firstDouble(ba,"chargingStatus");String state=cs==3.0?"Conectado · carga programada":(plug==0?"Desconectado":((plug==1||plug==3)?(cs==1.0?"Conectado · cargando":(cs==0.0?"Conectado · sin carga":"Conectado")):"Conector no informado"));addVehicleCard("🔋","Batería",level>=0?level+"%":"Nivel no disponible",(range>=0?range+" km estimados · ":"") + "Conector: "+state+". Salud SOH: no facilitada por Dacia.");}
     JSONObject cockpit=snapshot.optJSONObject("cockpit");JSONObject cr=cockpit==null?null:cockpit.optJSONObject("response");if(cr!=null){JSONObject ca=nestedAttributes(cr);if(ca!=null){String mileage=firstString(ca,"totalMileage");if(!mileage.matches("[0-9]+([.,][0-9]+)?"))mileage="";addVehicleCard("🚗","Cuadro de instrumentos",mileage.isEmpty()?"Kilometraje no devuelto":mileage+" km","Información facilitada por el servicio cockpit.");}else addVehicleCard("🚗","Cuadro de instrumentos","Servicio respondió","Dacia no facilitó valores de cuadro en esta consulta.");}else addVehicleCard("🚗","Cuadro de instrumentos","No disponible",cockpit==null?"Sin respuesta":cockpit.optString("error","Servicio no disponible"));
     JSONObject loc=snapshot.optJSONObject("location");JSONObject lr=loc==null?null:loc.optJSONObject("response");JSONObject la=nestedAttributes(lr);if(la!=null){String lat=firstString(la,"gpsLatitude"),lon=firstString(la,"gpsLongitude"),ts=firstString(la,"lastUpdateTime");addVehicleCard("📍","Localización",(!lat.isEmpty()&&!lon.isEmpty())?lat+", "+lon:"Coordenadas no disponibles",ts.isEmpty()?"Última posición recibida de Dacia":"Actualizada: "+ts);}else addVehicleCard("📍","Localización","No disponible",loc==null?"Sin respuesta":loc.optString("error","Servicio no disponible"));
     JSONObject lock=snapshot.optJSONObject("lockStatus");JSONObject lockResponse=lock==null?null:lock.optJSONObject("response");JSONObject lockAttrs=nestedAttributes(lockResponse);
     if(lock!=null&&lock.optBoolean("available")&&lockAttrs!=null){String state=firstString(lockAttrs,"lockStatus");String doors="";String[] doorKeys={"doorStatusDriver","doorStatusPassenger","doorStatusRearLeft","doorStatusRearRight","hatchStatus"};String[] doorNames={"Conductor","Pasajero","Trasera izq.","Trasera der.","Maletero"};for(int z=0;z<doorKeys.length;z++){String v=firstString(lockAttrs,doorKeys[z]);if(!v.isEmpty())doors+=(doors.isEmpty()?"":" · ")+doorNames[z]+": "+v;}addVehicleCard("🔒","Cerraduras",state.isEmpty()?"Estado recibido":state,doors.isEmpty()?"Dacia no facilitó el detalle de puertas":doors);}else addVehicleCard("🔒","Cerraduras","Sin datos para este vehículo",cleanVehicleError(lock));
     JSONObject tyres=snapshot.optJSONObject("tyrePressure");JSONObject tyreResponse=tyres==null?null:tyres.optJSONObject("response");JSONObject tyreAttrs=nestedAttributes(tyreResponse);
     if(tyres!=null&&tyres.optBoolean("available")&&tyreAttrs!=null){String[] keys={"flPressure","frPressure","rlPressure","rrPressure"};String[] names={"Del. izq.","Del. der.","Tras. izq.","Tras. der."};String values="";for(int z=0;z<keys.length;z++){String v=firstString(tyreAttrs,keys[z]);if(!v.isEmpty())values+=(values.isEmpty()?"":" · ")+names[z]+": "+v;}addVehicleCard("🛞","Presión de neumáticos",values.isEmpty()?"Respuesta sin valores de presión":"Valores recibidos de Dacia",values.isEmpty()?"El servicio no facilitó presiones":values+" (unidad original de la API)");}else addVehicleCard("🛞","Presión de neumáticos","No disponible para este vehículo",cleanVehicleError(tyres));
     JSONObject hv=snapshot.optJSONObject("hvacStatus");JSONObject hvResponse=hv==null?null:hv.optJSONObject("response");JSONObject hvAttrs=nestedAttributes(hvResponse);
     if(hv!=null&&hv.optBoolean("available")&&hvAttrs!=null){String raw=firstString(hvAttrs,"hvacStatus");String state="";if(raw.equalsIgnoreCase("off")||raw.equals("0"))state="Apagada";else if(raw.equalsIgnoreCase("on")||raw.equalsIgnoreCase("running")||raw.equals("1"))state="Encendida";else state=raw.isEmpty()?"Estado no informado":raw;String threshold=firstString(hvAttrs,"socThreshold");String cabin=firstString(hvAttrs,"internalTemperature");String detail=(threshold.isEmpty()?"":"Umbral mínimo de batería: "+threshold+"%")+(cabin.isEmpty()?"":(threshold.isEmpty()?"":" · ")+"Temperatura interior: "+cabin+" °C");addVehicleCard("🌡","Climatización",state,detail.isEmpty()?"Dacia no facilitó más parámetros":detail);}else addVehicleCard("🌡","Climatización","Sin datos",cleanVehicleError(hv));
     JSONObject sessions=snapshot.optJSONObject("charges");JSONObject sessionsResponse=sessions==null?null:sessions.optJSONObject("response");JSONObject sessionsAttrs=nestedAttributes(sessionsResponse);JSONArray sessionArray=sessionsAttrs==null?null:sessionsAttrs.optJSONArray("charges");String sessionsSummary="Dacia no ha devuelto sesiones en el periodo consultado";if(sessionArray!=null){sessionsSummary=sessionArray.length()+" sesiones recibidas en los últimos 90 días";if(sessionArray.length()>0){JSONObject latest=sessionArray.optJSONObject(0);if(latest!=null){String date=firstString(latest,"chargeStartDate");String duration=firstString(latest,"chargeDuration");if(!date.isEmpty())sessionsSummary+=" · Última: "+date;if(!duration.isEmpty())sessionsSummary+=" · Duración: "+duration+" min";}}}addVehicleCard("⚡","Sesiones de carga",sessions!=null&&sessions.optBoolean("available")?(sessionArray==null?"Respuesta recibida":sessionArray.length()+" sesiones"): "No disponible",sessions!=null&&sessions.optBoolean("available")?sessionsSummary:cleanVehicleError(sessions));
     JSONObject ch=snapshot.optJSONObject("chargeHistory");addVehicleCard("🧾","Historial de cargas",ch!=null&&ch.optBoolean("available")?"Historial agregado recibido":"No disponible",ch!=null&&ch.optBoolean("available")?"Dacia ha respondido a la consulta de historial.":cleanVehicleError(ch));
    }
    vehicleLoading=false;
   });}catch(Exception e){runOnUiThread(()->{if(vehicleMetrics!=null){vehicleMetrics.removeAllViews();vehicleMetrics.addView(infoCard("Error de consulta",e.getMessage()==null?"No se pudo consultar Dacia":e.getMessage()));}vehicleLoading=false;});}
  });
 }
 private String cleanVehicleError(JSONObject item){
  if(item==null)return "Sin respuesta del servicio.";
  String error=item.optString("error","");String low=error.toLowerCase(java.util.Locale.ROOT);
  if(low.contains("there is no data for this vin and uid"))return "Dacia responde HTTP 404: no publica datos para el VIN/UID de este vehículo en este servicio.";
  if(low.contains("specified url does not exist")||low.contains("not-found"))return "La ruta consultada no está disponible en este servicio Dacia.";
  if(low.contains("http 400")||low.contains("missingrequestparam"))return "Dacia rechazó la consulta por parámetros obligatorios.";
  return error.isEmpty()?"Dacia no ha facilitado este dato.":error;
 }
 private void confirmRemoteSignal(String target){
  if(!api.isLinked()){loginDialog();return;}
  boolean light="lights".equals(target);
  new AlertDialog.Builder(this).setTitle(light?"Parpadear luces":"Hacer sonar claxon")
   .setMessage(light?"¿Enviar a Dacia la orden de parpadear las luces para localizar el coche estacionado?":"¿Enviar a Dacia la orden de hacer sonar el claxon para localizar el coche estacionado?")
   .setNegativeButton("Cancelar",null).setPositiveButton("Confirmar",(d,w)->run(()->{
    String result=api.hornOrLights(target);
    HistoryStore.add(this,"MANDO REMOTO",result);
    return result;
   },res->new AlertDialog.Builder(this).setTitle("Respuesta de Dacia").setMessage(res).setPositiveButton("Aceptar",null).show())).show();
 }
 private void mapPage(LinearLayout body){
  sectionCard(body,"MAPA DEL VEHÍCULO","Posición GPS real comunicada por Dacia");
  LinearLayout info=card();body.addView(info);info.addView(text("📍 POSICIÓN DEL VEHÍCULO",13,white,true));TextView coords=text("Consultando ubicación…",11,muted,false);info.addView(coords);
  WebView map=new WebView(this);map.setBackgroundColor(Color.rgb(20,29,39));map.getSettings().setJavaScriptEnabled(true);map.getSettings().setDomStorageEnabled(true);map.getSettings().setLoadsImagesAutomatically(true);map.setWebViewClient(new WebViewClient());
  LinearLayout.LayoutParams mp=new LinearLayout.LayoutParams(-1,dp(390));mp.topMargin=dp(10);body.addView(map,mp);
  Button refresh=primary("↻ ACTUALIZAR UBICACIÓN");body.addView(refresh);refresh.setOnClickListener(v->loadMapLocation(coords,map));
  Button external=secondary("ABRIR EN GOOGLE MAPS");body.addView(external);external.setOnClickListener(v->{String value=(String)coords.getTag();if(value!=null&&!value.isEmpty())try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("geo:"+value+"?q="+value+"(Dacia%20Spring)")));}catch(Exception e){toast("No se pudo abrir Google Maps.");}else toast("Todavía no hay coordenadas disponibles.");});
  loadMapLocation(coords,map);
 }
 private void loadMapLocation(TextView coords,WebView map){if(!api.isLinked()){coords.setText("Vincula My Dacia para consultar la ubicación.");return;}io.execute(()->{try{org.json.JSONObject snap=api.vehicleSnapshot();org.json.JSONObject loc=snap.optJSONObject("location");org.json.JSONObject resp=loc==null?null:loc.optJSONObject("response");org.json.JSONObject a=nestedAttributes(resp);if(a==null)throw new Exception(loc==null?"Dacia no devolvió ubicación":loc.optString("error","Ubicación no disponible"));String lat=firstString(a,"gpsLatitude"),lon=firstString(a,"gpsLongitude");if(lat.isEmpty()||lon.isEmpty())throw new Exception("Dacia no devolvió coordenadas GPS.");double latitude=Double.parseDouble(lat),longitude=Double.parseDouble(lon);if(latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180)throw new Exception("Coordenadas GPS no válidas.");String point=lat+","+lon;String stamp=firstString(a,"lastUpdateTime");String html=mapHtml(latitude,longitude);runOnUiThread(()->{coords.setText(point+"\nÚltima actualización: "+(stamp.isEmpty()?"No indicada":stamp));coords.setTag(point);map.loadDataWithBaseURL("https://unpkg.com/",html,"text/html","UTF-8",null);});}catch(Exception e){runOnUiThread(()->{coords.setText("Ubicación no disponible: "+e.getMessage());map.loadDataWithBaseURL(null,"<html><body style='background:#141d27;color:white;padding:20px'>No se pudo cargar la posición GPS.</body></html>","text/html","UTF-8",null);});}});}
 private String mapHtml(double lat,double lon){return "<!doctype html><html><head><meta name='viewport' content='width=device-width, initial-scale=1, maximum-scale=1'><link rel='stylesheet' href='https://unpkg.com/leaflet@1.9.4/dist/leaflet.css'><style>html,body,#map{height:100%;margin:0;background:#141d27}</style></head><body><div id='map'></div><script src='https://unpkg.com/leaflet@1.9.4/dist/leaflet.js'></script><script>var p=["+lat+","+lon+"];var map=L.map('map').setView(p,16);L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png',{maxZoom:19,attribution:'© OpenStreetMap'}).addTo(map);var car=L.divIcon({className:'',html:'<div style=\"font-size:30px;text-shadow:0 1px 5px #000\">🚗</div>',iconSize:[36,36],iconAnchor:[18,18]});L.marker(p,{icon:car}).addTo(map).bindPopup('<b>Tu Dacia Spring</b>').openPopup();setTimeout(function(){map.invalidateSize()},500);</script></body></html>";}
 private void dataServicesPage(LinearLayout body){
  sectionCard(body,"CENTRO DE DATOS DEL VEHÍCULO","Consultas independientes a los servicios conectados Renault / Dacia. Cada bloque muestra el resultado real del servidor.");
  LinearLayout intro=card();body.addView(intro);
  intro.addView(text("✦ DATOS Y SERVICIOS · SPRING 2022",14,orange,true));
  intro.addView(text("Batería, energía, kilometraje, sesiones de carga, climatización, posición, mantenimiento, contratos y certificado de batería.",11,white,false));
  intro.addView(text("Los servicios se consultan por separado: un endpoint no disponible no bloquea el resto. Las funciones no admitidas por el modelo se identifican como tales.",10,muted,false));
  LinearLayout panel=col();body.addView(panel);
  TextView state=text(api.isLinked()?"Listo para consultar My Dacia":"Vincula tu cuenta My Dacia desde CUENTA",11,muted,false);panel.addView(state);
  Button refresh=primary("↻ CONSULTAR TODOS LOS SERVICIOS");panel.addView(refresh);
  LinearLayout results=col();panel.addView(results);
  refresh.setOnClickListener(v->loadDataServices(state,results,refresh));
  if(api.isLinked())loadDataServices(state,results,refresh);
  sectionCard(body,"LECTURA Y COMPATIBILIDAD","Spring eléctrico generación 2022 · la disponibilidad final depende del VIN, país y contratos activos.");
  body.addView(infoCard("🔋 Batería y carga","Nivel, autonomía, estado de conexión, tiempo restante y potencia/energía únicamente si Dacia las devuelve. La energía calculada se marca como estimación."));
  body.addView(infoCard("🚗 Cuadro y kilometraje","Lectura del totalMileage del servicio cockpit cuando está presente."));
  body.addView(infoCard("⚡ Sesiones de carga","Consulta /charges para registros por sesión. Es distinto del endpoint /charge-history, que puede no estar habilitado en este modelo."));
  body.addView(infoCard("🧰 Mantenimiento y garantía","Historial, próximas revisiones, libro digital, contratos y certificados: se consultan individualmente y se muestra la respuesta autorizada."));
  body.addView(infoCard("⛔ Funciones no disponibles","No se activan controles de claxon/luces, presión de neumáticos, cerraduras ni programación remota de carga si Dacia no los ofrece para el Spring 2022."));
 }
 private void loadDataServices(TextView state,LinearLayout results,Button button){
  if(!api.isLinked()){state.setText("Cuenta My Dacia sin vincular.");loginDialog();return;}
  state.setText("Consultando servicios de Renault…");results.removeAllViews();button.setEnabled(false);button.setText("CONSULTANDO…");
  io.execute(()->{
   try{
    JSONObject snap=api.vehicleSnapshot();
    runOnUiThread(()->{
     results.removeAllViews();
     addInstrumentCluster(results,snap);
     sectionCard(results,"01 · CUADRO E IDENTIDAD","Lecturas del cuadro y ficha técnica que My Dacia asocia a este VIN.");
     addSnapshotBlock(results,snap,"myrDashboard","▣","CUADRO DIGITAL","Lecturas remotas del cuadro My Dacia.");
     addSnapshotBlock(results,snap,"cockpit","🚗","KILOMETRAJE DEL VEHÍCULO","Totalizador comunicado por el vehículo.");
     addSnapshotBlock(results,snap,"myrConnectedVehicles","◈","IDENTIDAD Y CONECTIVIDAD","Modelo, familia, fechas, unidad de conectividad, servicios y privacidad.");
     sectionCard(results,"02 · BATERÍA Y ENERGÍA","Mediciones eléctricas devueltas por Dacia; sin cálculos presentados como lecturas.");
     addSnapshotBlock(results,snap,"batteryStatus","🔋","ESTADO DE BATERÍA","Nivel, autonomía, conector, potencia y tiempo restante.");
     addSnapshotBlock(results,snap,"myrStateRequest","↻","ESTADO AMPLIADO","Solicitud asíncrona de kilometraje, batería, neumáticos y mantenimiento.");
     addSnapshotBlock(results,snap,"batteryCertificate","🩺","CERTIFICADO DE BATERÍA","Documento o certificado asociado al vehículo, si el servicio lo facilita.");
     sectionCard(results,"03 · CARGA ELÉCTRICA","Estado y registros de recarga.");
     addSnapshotBlock(results,snap,"charges","⚡","SESIONES DE CARGA","Registros por sesión, si están habilitados.");
     addSnapshotBlock(results,snap,"chargeHistory","🧾","HISTORIAL DE RECARGA","Historial agregado, si está habilitado para este vehículo.");
     sectionCard(results,"04 · HABITÁCULO Y CLIMATIZACIÓN","Temperaturas y estado del sistema de climatización.");
     addSnapshotBlock(results,snap,"hvacStatus","❄","CLIMATIZACIÓN","Estado de climatización comunicado por el vehículo.");
     addSnapshotBlock(results,snap,"myrRemotes","⌁","FUNCIONES REMOTAS","Funciones disponibles y parámetros que My Dacia publica.");
     sectionCard(results,"05 · MANTENIMIENTO Y GARANTÍAS","Contratos, revisiones y servicios asociados.");
     addSnapshotBlock(results,snap,"contracts","📄","CONTRATOS Y GARANTÍAS","Coberturas, fechas, estados y límites contractuales.");
     addSnapshotBlock(results,snap,"maintenanceHistory","🧰","HISTORIAL DE MANTENIMIENTO","Intervenciones registradas, si existen.");
     addSnapshotBlock(results,snap,"upcomingMaintenance","🗓","PRÓXIMAS REVISIONES","Mantenimiento futuro registrado por Dacia.");
     addSnapshotBlock(results,snap,"maintenanceBooklet","📘","LIBRO DIGITAL","Libro digital de mantenimiento, si está disponible.");
     sectionCard(results,"06 · ESTADO, SEGURIDAD Y LOCALIZACIÓN","Alertas y estados que el servidor autorice a consultar.");
     addSnapshotBlock(results,snap,"tyrePressure","🛞","PRESIÓN DE NEUMÁTICOS","Mediciones TPMS si este Spring las comunica.");
     addSnapshotBlock(results,snap,"lockStatus","🔒","CERRADURAS","Estado de cierre si el vehículo lo devuelve.");
     addSnapshotBlock(results,snap,"location","📍","ÚLTIMA LOCALIZACIÓN","Última posición recibida, si está disponible.");
     state.setText("Consulta finalizada · "+java.text.DateFormat.getDateTimeInstance().format(new java.util.Date())+" · cada servicio tiene su propio estado.");
     button.setEnabled(true);button.setText("↻ ACTUALIZAR SERVICIOS");
    });
   }catch(Exception e){runOnUiThread(()->{state.setText("No se pudo completar la consulta: "+(e.getMessage()==null?"error":e.getMessage()));button.setEnabled(true);button.setText("↻ REINTENTAR");});}
  });
 }
 private void addInstrumentCluster(LinearLayout parent,JSONObject snap){
  JSONObject dashBlock=snap.optJSONObject("myrDashboard");JSONObject dash=dashBlock==null?null:dashBlock.optJSONObject("response");
  JSONObject cockpitBlock=snap.optJSONObject("cockpit");JSONObject cockpit=cockpitBlock==null?null:cockpitBlock.optJSONObject("response");
  JSONObject batteryBlock=snap.optJSONObject("batteryStatus");JSONObject battery=batteryBlock==null?null:batteryBlock.optJSONObject("response");
  JSONObject remotesBlock=snap.optJSONObject("myrRemotes");JSONObject remotes=remotesBlock==null?null:remotesBlock.optJSONObject("response");
  String mileage=findStringRecursive(dash,"totalMileage","mileage");if(mileage.isEmpty())mileage=findStringRecursive(cockpit,"totalMileage","mileage");
  if(!mileage.matches("[0-9]+([.,][0-9]+)?"))mileage="";
  String levelText=findStringRecursive(battery,"batteryLevel","stateOfCharge","soc","chargeLevel");int level=-1;try{level=(int)Double.parseDouble(levelText);}catch(Exception ignored){}
  String range=findStringRecursive(battery,"batteryAutonomy","autonomy","estimatedRange","range");if(!range.matches("[0-9]+([.,][0-9]+)?"))range="";
  String temp=findStringRecursive(remotes,"internalTemperature");String threshold=findStringRecursive(remotes,"hvacThreshold");
  String stamp=findStringRecursive(dash,"timestamp","lastUpdateTime");if(stamp.isEmpty())stamp=findStringRecursive(cockpit,"timestamp","lastUpdateTime");
  LinearLayout cluster=col();cluster.setPadding(dp(15),dp(13),dp(15),dp(13));cluster.setBackground(gradient(new int[]{Color.rgb(5,24,39),Color.rgb(10,17,29),Color.rgb(17,29,43)},18));LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);cp.bottomMargin=dp(9);parent.addView(cluster,cp);
  LinearLayout top=row();top.setGravity(Gravity.CENTER_VERTICAL);cluster.addView(top);
  LinearLayout titleCol=col();top.addView(titleCol,new LinearLayout.LayoutParams(0,-2,1));titleCol.addView(text("BREYDE · DIGITAL COCKPIT",13,Color.rgb(107,225,245),true));titleCol.addView(text("DACIA SPRING ELECTRIC  ·  CUADRO REMOTO",9,muted,true));
  TextView live=text("● LIVE",9,green,true);live.setPadding(dp(8),dp(5),dp(8),dp(5));live.setBackground(solid(Color.rgb(13,49,47),12));top.addView(live);
  View line=new View(this);line.setBackgroundColor(Color.rgb(36,83,103));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(1));lp.topMargin=dp(10);lp.bottomMargin=dp(10);cluster.addView(line,lp);
  LinearLayout main=row();main.setGravity(Gravity.CENTER_VERTICAL);cluster.addView(main);
  LinearLayout odo=col();odo.setGravity(Gravity.CENTER_VERTICAL);main.addView(odo,new LinearLayout.LayoutParams(0,-2,1));odo.addView(text("ODÓMETRO TOTAL",9,muted,true));
  TextView km=text(mileage.isEmpty()?"—":formatMetric(mileage," km"),30,Color.rgb(114,226,255),true);km.setSingleLine(true);km.setTextSize(30);odo.addView(km);
  odo.addView(text(mileage.isEmpty()?"SIN LECTURA DEL CUADRO":"LECTURA COMUNICADA POR DACIA",8,muted,true));
  FrameLayout gauge=new FrameLayout(this);LinearLayout.LayoutParams gp=new LinearLayout.LayoutParams(dp(88),dp(88));gp.leftMargin=dp(8);main.addView(gauge,gp);
  BatteryRing ring=new BatteryRing(this);gauge.addView(ring,new FrameLayout.LayoutParams(-1,-1));ring.setLevel(level);
  LinearLayout gaugeLabel=col();gaugeLabel.setGravity(Gravity.CENTER);gauge.addView(gaugeLabel,new FrameLayout.LayoutParams(-1,-1));gaugeLabel.addView(text(level>=0?level+"%":"—",20,white,true));gaugeLabel.addView(text("BATERÍA",8,muted,true));
  View line2=new View(this);line2.setBackgroundColor(Color.rgb(36,83,103));LinearLayout.LayoutParams lp2=new LinearLayout.LayoutParams(-1,dp(1));lp2.topMargin=dp(10);lp2.bottomMargin=dp(8);cluster.addView(line2,lp2);
  LinearLayout stats=row();stats.setGravity(Gravity.CENTER_VERTICAL);cluster.addView(stats);
  addCockpitStat(stats,"AUTONOMÍA",range.isEmpty()?"—":formatMetric(range," km"));
  addCockpitStat(stats,"TEMP. INTERIOR",temp.isEmpty()?"—":temp+" °C");
  addCockpitStat(stats,"CLIMA OBJETIVO",threshold.isEmpty()?"—":threshold+" °C");
  TextView foot=text(stamp.isEmpty()?"Última lectura: no indicada por Dacia":"ÚLTIMA LECTURA · "+stamp,8,muted,false);foot.setPadding(0,dp(9),0,0);cluster.addView(foot);
  cluster.addView(text("Los indicadores se rellenan solo con datos recibidos. La velocidad y las revoluciones no se muestran porque este servicio remoto no las está comunicando.",9,muted,false));
 }
 private void addCockpitStat(LinearLayout parent,String label,String value){
  LinearLayout cell=col();cell.setGravity(Gravity.CENTER);parent.addView(cell,new LinearLayout.LayoutParams(0,-2,1));cell.addView(text(value,14,white,true));cell.addView(text(label,8,muted,true));
 }
 private void addSnapshotBlock(LinearLayout parent,JSONObject snap,String key,String icon,String title,String hint){
  JSONObject block=snap.optJSONObject(key);boolean available=block!=null&&block.optBoolean("available");JSONObject response=block==null?null:block.optJSONObject("response");
  LinearLayout c=card();parent.addView(c);LinearLayout h=row();h.setGravity(Gravity.CENTER_VERTICAL);c.addView(h);h.addView(text(icon,21,Color.rgb(92,205,235),true));
  LinearLayout labels=col();labels.setPadding(dp(9),0,0,0);h.addView(labels,new LinearLayout.LayoutParams(0,-2,1));labels.addView(text(title,12,white,true));
  labels.addView(text(available?"DATOS RECIBIDOS":classifyApiStatus(block),9,available?green:muted,true));c.addView(text(hint,10,muted,false));
  if(!available){String error=block==null?"El servicio no respondió.":block.optString("error","Dacia no facilitó este dato.");c.addView(text(friendlyApiError(error),10,muted,false));return;}
  if("contracts".equals(key)&&response!=null){renderContractGroups(c,response);return;}
  if("myrStateRequest".equals(key)&&response!=null&&response.length()==0){c.addView(text("Dacia aceptó la consulta, pero no incluyó datos en esta respuesta inmediata.",10,muted,false));return;}
  if(response==null||response.length()==0){c.addView(text("Servicio consultado · sin campos de información en esta respuesta.",10,muted,false));return;}
  java.util.ArrayList<String> fields=new java.util.ArrayList<>();collectJsonFields(response,"",fields,0);
  if(fields.isEmpty()){c.addView(text("Dacia respondió, pero no incluyó valores que se puedan mostrar.",10,muted,false));return;}
  c.addView(text(fields.size()+" datos recibidos · valores originales del servicio",9,Color.rgb(94,196,222),true));LinearLayout grid=col();grid.setPadding(0,dp(6),0,0);c.addView(grid);
  for(String field:fields){int split=field.lastIndexOf("  =  ");if(split<0)continue;String path=field.substring(0,split),value=field.substring(split+5);String keyName=path.substring(path.lastIndexOf('.')+1);String label=humanFieldLabel(keyName,path);
   if("featureId".equalsIgnoreCase(keyName))value=featureDescription(value);else if("status".equalsIgnoreCase(keyName)||"statusLabel".equalsIgnoreCase(keyName))value=prettyStatus(value);else if(keyName.toLowerCase(java.util.Locale.ROOT).contains("date")&&value.length()>=10)value=displayDate(value);
   LinearLayout line=row();line.setGravity(Gravity.CENTER_VERTICAL);line.setPadding(0,dp(5),0,dp(5));grid.addView(line);TextView l=text(label,10,muted,false);line.addView(l,new LinearLayout.LayoutParams(0,-2,1));TextView v=text(value,11,white,true);v.setGravity(Gravity.RIGHT);v.setMaxWidth(dp(205));line.addView(v);View sep=new View(this);sep.setBackgroundColor(Color.rgb(42,54,67));grid.addView(sep,new LinearLayout.LayoutParams(-1,dp(1)));
  }
 }
 private String humanFieldLabel(String key,String path){
  String k=key.toLowerCase(java.util.Locale.ROOT);
  if(k.equals("featureid"))return "Función remota";if(k.equals("registrationdate"))return "Fecha de matriculación";if(k.equals("passtosalesdate"))return "Fecha de fabricación/venta";if(k.equals("enginetype"))return "Código de motor";if(k.equals("engineratio"))return "Relación de motor";if(k.equals("modelscr"))return "Código de variante";if(k.equals("model"))return "Modelo";if(k.equals("family"))return "Familia";if(k.equals("battery"))return "Batería";if(k.equals("tcu"))return "Unidad de conectividad";if(k.equals("radiotype"))return "Sistema multimedia";if(k.equals("gearbox"))return "Transmisión";if(k.equals("energy"))return "Energía";if(k.equals("bodytype"))return "Carrocería";if(k.equals("steeringside"))return "Lado del volante";
  if(k.equals("label"))return path.toLowerCase(java.util.Locale.ROOT).contains("country")?"País":"Descripción";if(k.equals("code")||k.equals("codigo"))return "Código técnico";if(k.equals("status")||k.equals("statuslabel"))return "Estado";if(k.equals("timestamp")||k.contains("lastupdated"))return "Última actualización";if(k.equals("batterylevel"))return "Nivel de batería";if(k.equals("batteryautonomy"))return "Autonomía";if(k.equals("chargingremainingtime"))return "Tiempo de carga restante";if(k.equals("chargingstatus"))return "Estado de carga";if(k.equals("plugstatus"))return "Conector";if(k.equals("charginginstantaneouspower"))return "Potencia instantánea";if(k.equals("hvacthreshold"))return "Temperatura objetivo";if(k.equals("internaltemperature"))return "Temperatura interior";if(k.equals("totalmileage"))return "Kilometraje total";if(k.equals("startdate"))return "Fecha de inicio";if(k.equals("enddate"))return "Fecha de finalización";if(k.equals("maximummileage"))return "Kilometraje máximo";if(k.equals("country"))return "País";if(k.equals("brand"))return "Marca";if(k.equals("privacymodestatus"))return "Modo de privacidad";if(k.equals("role"))return "Tipo de usuario";if(k.equals("linktype"))return "Tipo de vinculación";if(k.equals("durationmonths"))return "Duración (meses)";
  String out=key.replaceAll("([a-z])([A-Z])","$1 $2").replace("_"," ");return out.isEmpty()?"Dato":out.substring(0,1).toUpperCase(java.util.Locale.ROOT)+out.substring(1);
 }
 private String featureDescription(String id){
  if("202".equals(id))return "202 · Kilometraje";if("345".equals(id))return "345 · Salud de batería híbrida (no confirmada en este eléctrico)";if("366".equals(id))return "366 · Climatización remota";if("362".equals(id))return "362 · Área alcanzable en mapa";if("820".equals(id)||"204".equals(id))return id+" · Mantenimiento conectado / alertas";if("831".equals(id))return "831 · Presión de neumáticos";if("833".equals(id))return "833 · Pausa/reanudación de carga";if("12".equals(id))return "12 · Localizar vehículo";if("806".equals(id))return "806 · Climatización con temperatura ajustable";return id+" · Función publicada por Dacia";
 }
 private String prettyStatus(String value){if("on".equalsIgnoreCase(value))return "Activado";if("off".equalsIgnoreCase(value))return "Desactivado";if("ACTIVE".equalsIgnoreCase(value))return "Activo";if("ENDED".equalsIgnoreCase(value))return "Finalizado";if("SOON_EXPIRED".equalsIgnoreCase(value))return "Próximo a caducar";return value;}
 private String friendlyApiError(String error){
  String e=error==null?"":error.toLowerCase(java.util.Locale.ROOT);
  if(e.contains("http 404")||e.contains("not-found")||e.contains("not found"))return "Este servicio no ofrece una ruta disponible para esta cuenta o vehículo.";
  if(e.contains("http 400"))return "Renault rechazó los parámetros de esta consulta. Los demás bloques se muestran de forma independiente.";
  if(e.contains("http 401")||e.contains("http 403"))return "Renault requiere renovar o autorizar la sesión.";
  return "No hay datos disponibles en esta consulta. Detalle técnico: "+error;
 }
 private String humanizeJsonField(String field){
  String s=field;
  String[] keys={"startDate","endDate","maximumMileage","durationMonths","statusLabel","groupLabel","description","connectivityType","subscriptionDateTime","price","currency","code","type"};
  String[] names={"Inicio","Fin","Kilometraje máximo","Duración (meses)","Estado","Categoría","Descripción","Conectividad","Fecha de alta","Precio","Moneda","Código","Tipo"};
  for(int i=0;i<keys.length;i++)s=s.replace(keys[i],names[i]);
  s=s.replace("conditions[0].","Condiciones · ").replace("conditions[","Condiciones · ").replace("]  =","  =");
  return s;
 }
 private String displayDate(String value){
  if(value==null||value.length()<10)return value==null?"":value;
  try{java.text.SimpleDateFormat in=new java.text.SimpleDateFormat("yyyy-MM-dd",java.util.Locale.ROOT);java.util.Date d=in.parse(value.substring(0,10));return new java.text.SimpleDateFormat("dd/MM/yyyy",new java.util.Locale("es","ES")).format(d);}catch(Exception e){return value;}
 }
 private JSONArray findContractArray(JSONObject response){
  if(response==null)return null;
  JSONArray arr=response.optJSONArray("value");if(arr==null)arr=response.optJSONArray("Value");if(arr!=null)return arr;
  arr=response.optJSONArray("data");if(arr==null)arr=response.optJSONArray("Data");if(arr!=null)return arr;
  JSONObject data=response.optJSONObject("data");if(data!=null){arr=data.optJSONArray("value");if(arr==null)arr=data.optJSONArray("Value");if(arr!=null)return arr;}
  JSONObject result=response.optJSONObject("result");if(result!=null){arr=result.optJSONArray("value");if(arr!=null)return arr;arr=result.optJSONArray("data");}
  return arr;
 }
 private void renderContractGroups(LinearLayout parent,JSONObject response){
  JSONArray items=findContractArray(response);
  if(items==null){java.util.ArrayList<String> fields=new java.util.ArrayList<>();collectJsonFields(response,"",fields,0);for(String f:fields)parent.addView(text(humanizeJsonField(f),11,white,false));return;}
  if(items.length()==0){parent.addView(text("Renault no devuelve contratos asociados.",11,muted,false));return;}
  String[] groups={"WARRANTY_MAINTENANCE_CONTRACTS","WARRANTY","CONNECTED_SERVICES","OTHER"};
  String[] headings={"Planes de mantenimiento y extensiones","Garantías del vehículo","Servicios conectados","Otros contratos"};
  for(int g=0;g<groups.length;g++){
   LinearLayout section=col();boolean has=false;
   for(int i=0;i<items.length();i++){
    JSONObject item=items.optJSONObject(i);if(item==null)continue;
    String type=item.optString("type","");String group=item.optString("group","");
    boolean match=g==3?!(type.equals("WARRANTY_MAINTENANCE_CONTRACTS")||type.equals("WARRANTY")||type.equals("CONNECTED_SERVICES")):groups[g].equals(type);
    if(!match)continue;
    has=true;LinearLayout card=col();card.setPadding(dp(11),dp(10),dp(11),dp(10));card.setBackground(gradient(new int[]{Color.rgb(28,39,51),Color.rgb(22,30,40)},14));section.addView(card);
    String name=item.optString("description",item.optString("groupLabel",item.optString("code","Contrato Dacia")));
    card.addView(text(name,12,white,true));
    String status=item.optString("statusLabel",item.optString("status","Estado no indicado"));
    int statusColor="ACTIVE".equals(item.optString("status"))?green:("ENDED".equals(item.optString("status"))?muted:orange);
    card.addView(text(status,10,statusColor,true));
    String dates="";
    if(item.has("startDate"))dates+="Desde "+displayDate(item.optString("startDate"));
    if(item.has("endDate"))dates+=(dates.isEmpty()?"":"  ·  ")+"Hasta "+displayDate(item.optString("endDate"));
    if(!dates.isEmpty())card.addView(text(dates,10,muted,false));
    JSONArray conditions=item.optJSONArray("conditions");
    if(conditions!=null&&conditions.length()>0){JSONObject cond=conditions.optJSONObject(0);if(cond!=null&&cond.has("maximumMileage"))card.addView(text("Límite: "+cond.optString("maximumMileage")+" "+cond.optString("mileageUnit","km"),10,muted,false));}
    if(item.has("durationMonths"))card.addView(text("Duración: "+item.optInt("durationMonths")+" meses",9,muted,false));
    if(item.has("contractId"))card.addView(text("Referencia: "+item.optString("contractId"),9,muted,false));
   }
   if(has){parent.addView(text(headings[g],11,orange,true));parent.addView(section);}
  }
 }
 private String classifyApiStatus(JSONObject block){
  if(block==null)return "SIN RESPUESTA";
  String e=block.optString("error","").toLowerCase(java.util.Locale.ROOT);
  if(e.contains("401")||e.contains("403")||e.contains("unauthor")||e.contains("forbidden"))return "RESTRICCIÓN DE ACCESO";
  if(e.contains("404")||e.contains("not found"))return "ENDPOINT NO DISPONIBLE";
  if(e.contains("400")||e.contains("missingrequestparam"))return "SOLICITUD INCOMPATIBLE";
  if(e.contains("timeout")||e.contains("timed out"))return "TIEMPO DE ESPERA AGOTADO";
  return "SIN DATO · "+(e.isEmpty()?"SIN DETALLE": "ERROR DEL SERVICIO");
 }
 private int countJsonValues(Object node){
  if(node==null||node==JSONObject.NULL)return 0;
  if(node instanceof JSONObject){int n=0;JSONObject o=(JSONObject)node;java.util.Iterator<String> it=o.keys();while(it.hasNext())n+=countJsonValues(o.opt(it.next()));return n;}
  if(node instanceof JSONArray){int n=0;JSONArray a=(JSONArray)node;for(int i=0;i<a.length();i++)n+=countJsonValues(a.opt(i));return n;}
  return 1;
 }
 private void collectJsonFields(Object node,String path,java.util.List<String> out,int depth){
  if(node==null||node==JSONObject.NULL||out.size()>=48||depth>8)return;
  if(node instanceof JSONObject){
   JSONObject o=(JSONObject)node;java.util.Iterator<String> it=o.keys();while(it.hasNext()&&out.size()<48){String k=it.next();String low=k.toLowerCase(java.util.Locale.ROOT);if(low.contains("token")||low.contains("password")||low.contains("secret")||low.contains("authorization")||low.equals("vin")||low.contains("accountid")||low.equals("securityprotocol")||low.equals("firstname")||low.equals("lastname")||low.equals("createdby")||low.equals("lastmodifiedby"))continue;collectJsonFields(o.opt(k),path.isEmpty()?k:path+"."+k,out,depth+1);}
  }else if(node instanceof JSONArray){
   JSONArray a=(JSONArray)node;for(int i=0;i<a.length()&&out.size()<48;i++)collectJsonFields(a.opt(i),path+"["+i+"]",out,depth+1);
  }else{
   String value=String.valueOf(node);if(value.length()>140)value=value.substring(0,137)+"…";
   out.add(path+"  =  "+value);
  }
 }
 private void myDaciaPage(LinearLayout body){
  sectionCard(body,"MI DACIA","Tu área de cliente dentro de BREYDE SPRING · información consultada directamente a Renault.");
  LinearLayout intro=card();body.addView(intro);
  intro.addView(text("🚗 ÁREA PERSONAL DACIA",15,orange,true));
  intro.addView(text(api.isLinked()?api.vehicle():"Cuenta My Dacia pendiente de vincular",12,white,true));
  intro.addView(text("Contratos, garantías, mantenimiento y documentación que los servicios conectados permitan consultar para tu cuenta y VIN.",10,muted,false));
  if(!api.isLinked()){
   Button link=primary("VINCULAR CUENTA MY DACIA");body.addView(link);link.setOnClickListener(v->loginDialog());
   body.addView(infoCard("Acceso protegido","Los datos personales solo se consultan después de vincular tu propia cuenta My Dacia. No se muestran datos de ejemplo."));
   return;
  }
  LinearLayout panel=card();body.addView(panel);
  TextView state=text("Listo para consultar los datos disponibles en Renault.",10,muted,false);panel.addView(state);
  Button refresh=primary("↻ ACTUALIZAR MI DACIA");panel.addView(refresh);
  LinearLayout results=col();panel.addView(results);
  refresh.setOnClickListener(v->loadMyDacia(state,results,refresh));
  loadMyDacia(state,results,refresh);
  sectionCard(body,"DOCUMENTOS Y GESTIONES","Disponibilidad según los servicios autorizados de tu cuenta.");
  body.addView(infoCard("🧾 Facturas y recibos","La API de vehículo integrada actualmente no proporciona una consulta de facturas verificable. No se generan ni simulan documentos."));
  body.addView(infoCard("🗓 Citas de taller","La API de vehículo integrada actualmente no confirma citas ni permite consultar la agenda del concesionario. Compruébalas en el área oficial My Dacia."));
  Button official=secondary("ABRIR ÁREA OFICIAL DACIA");body.addView(official);official.setOnClickListener(v->openUrl("https://www.dacia.es/"));
  body.addView(infoCard("Privacidad y exactitud","Cada bloque indica si Renault ha respondido o si el servicio no está disponible. Los datos no recibidos no se sustituyen por valores inventados."));
 }
 private void loadMyDacia(TextView state,LinearLayout results,Button button){
  if(!api.isLinked()){state.setText("Vincula primero tu cuenta My Dacia.");return;}
  state.setText("Consultando Renault…");results.removeAllViews();button.setEnabled(false);button.setText("CONSULTANDO…");
  io.execute(()->{
   try{
    JSONObject snap=api.vehicleSnapshot();
    runOnUiThread(()->{
     results.removeAllViews();
     sectionCard(results,"CONTRATOS Y GARANTÍAS","Coberturas y servicios asociados que Renault devuelve para este vehículo.");
     addSnapshotBlock(results,snap,"contracts","📄","CONTRATOS DACIA","Contratos conectados, garantía y mantenimiento contratado.");
     sectionCard(results,"MANTENIMIENTO Y REVISIONES","Registros disponibles en los servicios Renault.");
     addSnapshotBlock(results,snap,"maintenanceHistory","🧰","HISTORIAL DE INTERVENCIONES","Operaciones de mantenimiento registradas.");
     addSnapshotBlock(results,snap,"upcomingMaintenance","🗓","PRÓXIMAS REVISIONES","Próximas operaciones si están registradas.");
     addSnapshotBlock(results,snap,"maintenanceBooklet","📘","LIBRO DIGITAL DE MANTENIMIENTO","Libro digital si está habilitado para la cuenta.");
     sectionCard(results,"BATERÍA Y CERTIFICADOS","Documentación técnica que el servicio permita recuperar.");
     addSnapshotBlock(results,snap,"batteryCertificate","🔋","CERTIFICADO DE BATERÍA","Certificado disponible para este VIN, si Renault lo facilita.");
     state.setText("Consulta completada · "+java.text.DateFormat.getDateTimeInstance().format(new java.util.Date())+" · respuestas reales de Renault.");
     button.setEnabled(true);button.setText("↻ ACTUALIZAR MI DACIA");
    });
   }catch(Exception e){
    String error=e.getMessage()==null?"Error de consulta":e.getMessage();
    runOnUiThread(()->{state.setText("No se pudo consultar My Dacia: "+error);button.setEnabled(true);button.setText("↻ REINTENTAR");});
   }
  });
 }
 private void contractsPage(LinearLayout body){
  sectionCard(body,"MIS CONTRATOS DACIA","Consulta online de contratos, garantías y servicios asociados a tu Spring.");
  body.addView(infoCard("Datos directos de Renault","La pestaña solicita los contratos a la cuenta My Dacia vinculada. Solo se mostrarán los datos que el servidor autorice y devuelva."));
  LinearLayout panel=card();body.addView(panel);
  TextView contractStatus=text(api.isLinked()?"Preparado para consultar My Dacia":"Vincula primero tu cuenta My Dacia",11,muted,false);panel.addView(contractStatus);
  Button refresh=primary("↻ CONSULTAR CONTRATOS ONLINE");panel.addView(refresh);
  TextView contractData=text("",11,white,false);contractData.setTextIsSelectable(true);contractData.setTypeface(Typeface.MONOSPACE);contractData.setPadding(0,dp(8),0,dp(4));panel.addView(contractData);
  refresh.setOnClickListener(v->loadContracts(contractStatus,contractData,refresh));
  if(api.isLinked())loadContracts(contractStatus,contractData,refresh);
  sectionCard(body,"QUÉ SE CONSULTA","Renault puede devolver cada bloque o indicar que no está disponible para este vehículo/cuenta.");
  body.addView(infoCard("Servicios conectados","Contratos y vigencia de los servicios conectados, cuando estén asociados."));
  body.addView(infoCard("Garantías","Cobertura y fechas que Renault tenga registradas."));
  body.addView(infoCard("Mantenimiento","Planes de mantenimiento y contratos asociados, si existen."));
 }
 private void loadContracts(TextView state,TextView data,Button button){
  if(!api.isLinked()){state.setText("Cuenta My Dacia sin vincular.");loginDialog();return;}
  state.setText("Conectando con Renault y consultando contratos…");data.setText("");button.setEnabled(false);button.setText("CONSULTANDO…");
  io.execute(()->{
   try{
    JSONObject response=api.vehicleContracts();
    String pretty=response.toString(2);
    runOnUiThread(()->{state.setText("Respuesta recibida directamente de Renault · "+java.text.DateFormat.getDateTimeInstance().format(new java.util.Date()));data.setText(pretty);button.setEnabled(true);button.setText("↻ ACTUALIZAR CONTRATOS");});
   }catch(Exception e){
    String error=e.getMessage()==null?"Error de consulta":e.getMessage();
    runOnUiThread(()->{state.setText("Renault no ha permitido completar la consulta.");data.setText(error+"\\n\\nNo se han inventado contratos. Comprueba la conexión o vuelve a intentarlo.");button.setEnabled(true);button.setText("↻ REINTENTAR CONSULTA");});
   }
  });
 }
 private void mediaPage(LinearLayout body){
  sectionCard(body,"MEDIA NAV EVOLUTION","Sistema multimedia del Dacia Spring Comfort Plus 2022");
  body.addView(infoCard("Mapas GPS","Las actualizaciones oficiales de cartografía se gestionan con Dacia Map Update y el procedimiento USB compatible con el equipo."));
  body.addView(infoCard("Software del navegador","La comprobación e instalación de firmware se realiza con el procedimiento oficial Media Nav Evolution Toolbox cuando exista una versión compatible."));
  body.addView(infoCard("Desde BREYDE SPRING","Esta pestaña organiza la información y el proceso. La API remota del vehículo no instala firmware del navegador ni del sistema del coche."));
  Button maps=primary("INFORMACIÓN OFICIAL DACIA");body.addView(maps);maps.setOnClickListener(v->openUrl("https://www.dacia.es/")); 
  body.addView(infoCard("Versión instalada","Anota aquí la versión que aparece en Ajustes → Sistema → Versión del sistema. Todavía no se ha consultado automáticamente."));
 }
 private void accountPage(LinearLayout body){
  sectionCard(body,"CUENTA MY DACIA","Conexión segura con tu vehículo");
  body.addView(infoCard("Estado",api.isLinked()?"Cuenta vinculada · "+api.vehicle():"Todavía no hay una cuenta vinculada."));
  LinearLayout identity=card();body.addView(identity);identity.addView(text("IDENTIDAD DEL VEHÍCULO",12,orange,true));identity.addView(text("Nombre visible: "+getVehicleDisplayName(),12,white,true));Button name=secondary("CAMBIAR NOMBRE");identity.addView(name);name.setOnClickListener(v->editVehicleIdentity());identity.addView(text("Matrícula: "+(getVehiclePlate().isEmpty()?"Sin configurar":getVehiclePlate()),12,white,true));Button plate=secondary("EDITAR MATRÍCULA");identity.addView(plate);plate.setOnClickListener(v->editVehiclePlate());
  Button link=primary(api.isLinked()?"VOLVER A VINCULAR":"VINCULAR MY DACIA");body.addView(link);link.setOnClickListener(v->loginDialog());
  body.addView(infoCard("Privacidad","La sesión se guarda cifrada en este dispositivo. La aplicación no muestra la contraseña en la pantalla principal."));
  body.addView(infoCard("Servicios conectados","La disponibilidad de cada dato depende del equipamiento, los permisos de la cuenta y los servicios activos de Dacia."));
 }
 private void sectionCard(LinearLayout body,String title,String subtitle){LinearLayout h=col();h.setPadding(dp(2),dp(7),dp(2),dp(8));body.addView(h);h.addView(text(title,14,white,true));h.addView(text(subtitle,10,muted,false));}
 private LinearLayout infoCard(String title,String detail){LinearLayout c=card();c.addView(text(title,13,white,true));c.addView(text(detail,11,muted,false));return c;}
 private void openUrl(String url){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception e){toast("No se pudo abrir el enlace.");}}



 private class BatteryRing extends View {
  private final android.graphics.Paint p=new android.graphics.Paint(3);
  private int level=-1;
  BatteryRing(Context c){super(c);setLayerType(View.LAYER_TYPE_SOFTWARE,null);}
  void setLevel(int value){level=value;invalidate();}
  @Override protected void onDraw(android.graphics.Canvas canvas){super.onDraw(canvas);float w=getWidth(),h=getHeight(),cx=w/2,cy=h/2,r=Math.min(w,h)*.42f;p.setStyle(android.graphics.Paint.Style.STROKE);p.setStrokeWidth(dp(7));p.setStrokeCap(android.graphics.Paint.Cap.ROUND);p.setColor(Color.rgb(53,69,81));canvas.drawArc(cx-r,cy-r,cx+r,cy+r,-90,360,false,p);if(level>=0){p.setColor(level<20?Color.rgb(239,75,75):(level<50?Color.rgb(244,174,55):green));canvas.drawArc(cx-r,cy-r,cx+r,cy+r,-90,360f*Math.max(0,Math.min(100,level))/100f,false,p);}}
 }

 private class BatteryGlyph extends View {
  private final android.graphics.Paint paint=new android.graphics.Paint(3);private int level=-1;
  BatteryGlyph(Context c){super(c);}void setLevel(int v){level=v;invalidate();}
  @Override protected void onDraw(android.graphics.Canvas canvas){super.onDraw(canvas);float w=getWidth(),h=getHeight(),left=w*.16f,top=h*.13f,right=w*.84f,bottom=h*.91f;float capW=w*.30f,capH=h*.10f;paint.setStyle(android.graphics.Paint.Style.FILL);paint.setColor(Color.rgb(205,216,225));canvas.drawRoundRect(w*.35f,top-capH,right-capW*.3f,top+dp(2),dp(3),dp(3),paint);paint.setStyle(android.graphics.Paint.Style.STROKE);paint.setStrokeWidth(dp(2));paint.setColor(Color.rgb(205,216,225));canvas.drawRoundRect(left,top,right,bottom,dp(5),dp(5),paint);if(level>=0){int color=level<20?Color.rgb(239,75,75):(level<50?Color.rgb(244,174,55):Color.rgb(65,210,139));paint.setStyle(android.graphics.Paint.Style.FILL);paint.setColor(color);float innerTop=top+dp(4),innerBottom=bottom-dp(4);float available=innerBottom-innerTop;float fill=available*Math.max(0,Math.min(100,level))/100f;canvas.drawRoundRect(left+dp(4),innerBottom-fill,right-dp(4),innerBottom,dp(2),dp(2),paint);}}
 }
 private LinearLayout card(){LinearLayout l=col();l.setPadding(dp(16),dp(15),dp(16),dp(15));l.setBackground(gradient(new int[]{panel,Color.rgb(22,30,40)},18));return l;}
 private LinearLayout metricCell(String icon,String label,TextView value){LinearLayout cell=col();cell.setGravity(Gravity.CENTER);TextView symbol=text(icon,13,orange,true);cell.addView(symbol);cell.addView(value);TextView caption=text(label,10,muted,false);cell.addView(caption);return cell;}
 private String getVehicleDisplayName(){return getSharedPreferences("vehicle_identity",MODE_PRIVATE).getString("display_name","ROMI");}
 private String getVehiclePlate(){return getSharedPreferences("vehicle_identity",MODE_PRIVATE).getString("plate","");}
 private void editVehicleIdentity(){EditText input=edit("Nombre del vehículo");input.setText(getVehicleDisplayName());new AlertDialog.Builder(this).setTitle("Nombre del vehículo").setMessage("Este nombre solo se mostrará en BREYDE SPRING.").setView(input).setNegativeButton("Cancelar",null).setPositiveButton("Guardar",(d,w)->{String name=input.getText().toString().trim();if(name.isEmpty()){toast("Escribe un nombre.");return;}getSharedPreferences("vehicle_identity",MODE_PRIVATE).edit().putString("display_name",name).apply();if(vehicleName!=null)vehicleName.setText(name);}).show();}
 private void editVehiclePlate(){EditText input=edit("Matrícula del vehículo");input.setText(getVehiclePlate());input.setInputType(0x00000001|0x00001000);new AlertDialog.Builder(this).setTitle("Matrícula").setMessage("Introduce la matrícula tal como aparece en el coche.").setView(input).setNegativeButton("Cancelar",null).setPositiveButton("Guardar",(d,w)->{String plate=input.getText().toString().trim().toUpperCase(java.util.Locale.ROOT);getSharedPreferences("vehicle_identity",MODE_PRIVATE).edit().putString("plate",plate).apply();if(heroPlate!=null)heroPlate.setText(plate.isEmpty()?"EDITAR PLACA":plate);}).show();}
 private void loadCarImage(ImageView target){
  io.execute(()->{try{
   java.net.URL u=new java.net.URL("https://1.bp.blogspot.com/-rzg-k1rNd24/YYhwvlL26VI/AAAAAAAAev0/f9SsewGwXKEtizA1PnEHRL-7Gb4BkNZ1ACLcBGAsYHQ/s1061/dacia-spring-noir-magma.jpg");
   java.net.HttpURLConnection c=(java.net.HttpURLConnection)u.openConnection();c.setConnectTimeout(12000);c.setReadTimeout(15000);c.setInstanceFollowRedirects(true);
   android.graphics.Bitmap source=android.graphics.BitmapFactory.decodeStream(c.getInputStream());c.disconnect();
   if(source!=null){
    android.graphics.Bitmap bmp=source.copy(android.graphics.Bitmap.Config.ARGB_8888,true);
    int w=bmp.getWidth(),h=bmp.getHeight();int[] px=new int[w*h];bmp.getPixels(px,0,w,0,0,w,h);
    for(int y=0;y<h;y++)for(int x=0;x<w;x++){
     int i=y*w+x,col=px[i],r=Color.red(col),g=Color.green(col),b=Color.blue(col);
     int max=Math.max(r,Math.max(g,b)),min=Math.min(r,Math.min(g,b));
     boolean neutral=max-min<34;
     // Remove the pale floor/oval shadow below the vehicle, preserving dark tyres.
     if((r>226&&g>226&&b>226)||(y>h*0.70&&neutral&&max>48&&max<224))px[i]=Color.TRANSPARENT;
    }
    bmp.setPixels(px,0,w,0,0,w,h);
    runOnUiThread(()->target.setImageBitmap(bmp));
   }
  }catch(Exception ignored){}});
 }
 private void refreshVehicleData(){
  if(!api.isLinked()||refreshing)return;refreshing=true;
  if(batteryUpdated!=null)batteryUpdated.setText("Consultando datos reales de Dacia…");
  io.execute(()->{try{
   JSONObject response=api.batteryStatus();
   JSONObject a=nestedAttributes(response);if(a==null)a=response;final JSONObject batterySnapshot=a;
   JSONObject cockpitAttrs=null,details=null;
   try{cockpitAttrs=nestedAttributes(api.cockpitStatus());}catch(Exception ignored){}
   try{details=api.vehicleDetails();}catch(Exception ignored){}
   int level=findIntRecursive(a,"batteryLevel","stateOfCharge","soc","chargeLevel");
   int range=findIntRecursive(a,"batteryAutonomy","autonomy","estimatedRange","range");
   int remaining=findIntRecursive(a,"chargingRemainingTime","chargingRemainingTimeEstimated","estimatedChargingTime","remainingChargingTime","timeToFullCharge");
   int plug=findIntRecursive(a,"plugStatus");double charging=findDoubleRecursive(a,"chargingStatus");
   String stamp=findStringRecursive(a,"timestamp","chargingRemainingTimeLastUpdateDateTime","lastUpdateTime");
   String volts=findStringRecursive(a,"batteryVoltage","voltage"),temp=findStringRecursive(a,"batteryTemperature","temperature");
   String power=findStringRecursive(a,"chargingInstantaneousPower","instantaneousPower","chargingPower","chargePower","powerKw","chargingPowerKw");
   String mileage=findStringRecursive(cockpitAttrs,"totalMileage","mileage","odometer","totalMileageKm","mileageValue","mileageInKm");
   if(mileage.isEmpty())mileage=findValueByKeyContains(api.cockpitStatus(),"mileage","odometer");
   if(!mileage.matches("[0-9]+([.,][0-9]+)?"))mileage="";
   String plate=findStringRecursive(details,"registrationNumber","licensePlate","plateNumber","registration","licensePlateNumber","vehicleRegistration");
   if(plate.isEmpty())plate=findValueByKeyContains(details,"registration","licenseplate");
   String energy=findStringRecursive(a,"batteryEnergy","remainingEnergy","energyAvailable","batteryAvailableEnergy","batteryRemainingEnergy","availableEnergy");
   String consumption=findStringRecursive(a,"averageConsumption","averageEnergyConsumption","consumption","energyConsumption","averageConsumptionKwhPer100Km");
   if(consumption.isEmpty())consumption=findStringRecursive(details,"averageConsumption","averageEnergyConsumption","consumption","energyConsumption","averageConsumptionKwhPer100Km");
   String connectionSpeed=findStringRecursive(a,"connectionSpeed","networkSpeed","downloadSpeed","linkSpeedMbps");
   if(connectionSpeed.isEmpty())connectionSpeed=findStringRecursive(details,"connectionSpeed","networkSpeed","downloadSpeed","linkSpeedMbps");
   double energyKwh=Double.NaN;
   if(!energy.isEmpty()){try{energyKwh=Double.parseDouble(energy.replace(",", "."));}catch(Exception ignored){}}
   // No estimar kWh a partir del porcentaje: mostrar solo energía devuelta por Dacia.
   final String energyDisplay=Double.isNaN(energyKwh)?"No facilitada por Dacia":String.format(java.util.Locale.ROOT,"%.1f kWh",energyKwh);
   final String powerDisplay=power.isEmpty()?"No disponible en la respuesta Dacia":power+" kW";
   final String mileageDisplay=mileage.isEmpty()?"Kilometraje no devuelto por Dacia":formatMetric(mileage," km");
   final String plateDisplay=plate.isEmpty()?(getVehiclePlate().isEmpty()?"EDITAR PLACA":getVehiclePlate()):plate.toUpperCase(java.util.Locale.ROOT);
   final String plateIdDisplay=plate.isEmpty()?(getVehiclePlate().isEmpty()?"Matrícula no configurada":getVehiclePlate()):plateDisplay;
   final String mileageCompact=mileage.isEmpty()?"—":formatMetric(mileage,"");
   final String energyCompact=Double.isNaN(energyKwh)?"—":String.format(java.util.Locale.ROOT,"%.1f",energyKwh);
   final String consumptionDisplay=consumption.isEmpty()?"—":consumption+(consumption.toLowerCase(java.util.Locale.ROOT).contains("kwh")?"":" kWh/100km");
   final String connectionDisplay=connectionSpeed.isEmpty()?"Conexión: guardada · En línea":"Conexión: "+connectionSpeed+" Mbps · En línea";
   final String state=charging==3.0?"CONECTADO · 🕒 CARGA PROGRAMADA":(plug==0?"DESCONECTADO":((plug==1||plug==3)?(charging==1.0?"CONECTADO · ⚡ CARGANDO":(charging==0.0?"CONECTADO · SIN CARGA":(charging==-1.0?"CONECTADO · ERROR DE CARGA":"CONECTADO"))):(charging==1.0?"CONECTADO · ⚡ CARGANDO":(charging==0.0?"CONECTADO · SIN CARGA":"CONECTOR NO INFORMADO"))));
   final boolean chargingNow=(plug==1||plug==3)&&charging==1.0;
   final String tech="Cable: "+(plug==0?"Desconectado":(plug==1||plug==3?"Conectado":"No informado"))+" · Potencia instantánea: "+powerDisplay+"\nVoltaje: "+(volts.isEmpty()?"No facilitado":volts+" V")+" · Temperatura: "+(temp.isEmpty()?"No facilitada":temp);
   runOnUiThread(()->{
    if(batteryValue!=null){batteryValue.setText(level>=0?level+"%":"—");batteryProgress.setLevel(level);if(batteryStatLevel!=null)batteryStatLevel.setText(level>=0?level+"%":"—");if(batteryStatRange!=null)batteryStatRange.setText(range>=0?range+" km":"—");if(batteryStatFull!=null)batteryStatFull.setText(remaining>0?(remaining/60)+" h "+(remaining%60)+" min":"—");if(batteryStat80!=null&&remaining>0&&level>=0&&level<100){int t80=Math.max(0,(int)Math.round(remaining*(80.0-level)/(100.0-level)));batteryStat80.setText((t80/60>0?(t80/60)+" h ":"")+(t80%60)+" min");}if(batteryGlyph!=null)batteryGlyph.setLevel(level);batteryCharge.setText(state);batteryRange.setText(range>=0?range+" km":"No disponible en Dacia");batteryTime.setText(remaining>0?(remaining/60)+" h "+(remaining%60)+" min":(chargingNow?"Tiempo no facilitado por Dacia":"—"));batteryUpdated.setText(stamp.isEmpty()?"Datos consultados directamente a Dacia":"Actualizado: "+stamp.replace("T"," ").replace("Z"," UTC"));if(batteryTechnical!=null)batteryTechnical.setText(tech);if(batteryDetails!=null){batteryDetails.removeAllViews();appendBatteryFields(batteryDetails,batterySnapshot,0);}}
    if(heroRange!=null)heroRange.setText(range>=0?formatMetric(String.valueOf(range),""):"—");
    if(heroMileage!=null)heroMileage.setText(mileageCompact);
    if(heroEnergy!=null)heroEnergy.setText(energyCompact);
    if(heroConsumption!=null)heroConsumption.setText(consumptionDisplay);
    if(heroGeneral!=null)heroGeneral.setText(api.isLinked()?"Conectado · "+(level>=0?level+"%":"En línea"):"Sin conexión");
    if(heroConnection!=null)heroConnection.setText(connectionDisplay);
    if(batteryVehicleId!=null)batteryVehicleId.setText("ID: "+plateIdDisplay);
    if(batteryPlug!=null)batteryPlug.setText("Enchufe: "+(plug==0?"Desconectado":((plug==1||plug==3)?"Conectado":"No informado")));
    if(batteryFinish!=null&&remaining>0){java.util.Calendar endTime=java.util.Calendar.getInstance();endTime.add(java.util.Calendar.MINUTE,remaining);batteryFinish.setText("Fin estimado · "+String.format(java.util.Locale.getDefault(),"%02d:%02d",endTime.get(java.util.Calendar.HOUR_OF_DAY),endTime.get(java.util.Calendar.MINUTE)));}
    if(battery80!=null&&remaining>0&&level>=0&&level<100){int to80=Math.max(0,(int)Math.round(remaining*(80.0-level)/(100.0-level)));battery80.setText("ϟ  Estimado al 80%: ~"+(to80/60>0?(to80/60)+" h ":"")+ (to80%60)+" min");}
    if(heroPlate!=null)heroPlate.setText(plateDisplay);
    if(batterySoh!=null&&batterySoh.getText().toString().isEmpty())batterySoh.setText("SOH · "+getDataActSoh());
    refreshing=false;
   });
  }catch(Exception e){runOnUiThread(()->{if(batteryUpdated!=null)batteryUpdated.setText("No se pudieron consultar los datos: "+(e.getMessage()==null?"error de conexión":e.getMessage()));refreshing=false;});}});
 }
 private void appendBatteryFields(LinearLayout target,Object node,int depth){
  if(node==null||depth>5||target.getChildCount()>=18)return;
  if(node instanceof JSONObject){
   JSONObject obj=(JSONObject)node;java.util.Iterator<String> it=obj.keys();
   while(it.hasNext()&&target.getChildCount()<18){
    String key=it.next();Object value=obj.opt(key);
    if(value==null||JSONObject.NULL.equals(value))continue;
    if(value instanceof JSONObject||value instanceof JSONArray){appendBatteryFields(target,value,depth+1);continue;}
    String raw=String.valueOf(value).trim();if(raw.isEmpty()||raw.equals("-1"))continue;
    String label=humanBatteryLabel(key);String shown=raw;
    if(key.toLowerCase(java.util.Locale.ROOT).contains("timestamp")||key.toLowerCase(java.util.Locale.ROOT).contains("date"))shown=raw.replace("T"," ").replace("Z"," UTC");
    if(key.toLowerCase(java.util.Locale.ROOT).contains("autonomy")||key.toLowerCase(java.util.Locale.ROOT).contains("range"))shown=raw+" km";
    else if(key.toLowerCase(java.util.Locale.ROOT).contains("power"))shown=raw+" kW";
    else if(key.toLowerCase(java.util.Locale.ROOT).contains("voltage"))shown=raw+" V";
    else if(key.toLowerCase(java.util.Locale.ROOT).contains("temperature"))shown=raw+" °C";
    LinearLayout line=row();line.setGravity(Gravity.CENTER_VERTICAL);line.setPadding(0,dp(3),0,dp(3));target.addView(line,new LinearLayout.LayoutParams(-1,-2));
    TextView l=text(label,10,muted,false);line.addView(l,new LinearLayout.LayoutParams(0,-2,1));
    TextView v=text(shown,11,white,true);v.setGravity(Gravity.RIGHT);line.addView(v);
    View separator=new View(this);separator.setBackgroundColor(Color.rgb(42,54,67));target.addView(separator,new LinearLayout.LayoutParams(-1,dp(1)));
   }
  }else if(node instanceof JSONArray){JSONArray ar=(JSONArray)node;for(int i=0;i<ar.length()&&target.getChildCount()<12;i++)appendBatteryFields(target,ar.opt(i),depth+1);}
 }
 private String humanBatteryLabel(String key){
  String k=key.toLowerCase(java.util.Locale.ROOT).replace("_","").replace("-","");
  if(k.contains("batterylevel")||k.equals("soc")||k.contains("stateofcharge"))return "Nivel de batería";
  if(k.contains("autonomy")||k.contains("range"))return "Autonomía";
  if(k.contains("chargingremaining")||k.contains("remainingtime")||k.contains("timetofull"))return "Tiempo restante";
  if(k.contains("plugstatus"))return "Conexión del enchufe";
  if(k.contains("chargingstatus"))return "Estado de carga";
  if(k.contains("instantaneouspower")||k.contains("chargingpower"))return "Potencia de carga";
  if(k.contains("voltage"))return "Voltaje";
  if(k.contains("temperature"))return "Temperatura";
  if(k.contains("timestamp")||k.contains("lastupdate"))return "Última lectura";
  if(k.contains("energy"))return "Energía disponible";
  String out=key.replaceAll("([a-z])([A-Z])","$1 $2").replace("_"," ");
  return out.substring(0,1).toUpperCase(java.util.Locale.ROOT)+out.substring(1);
 }
 private String findStringRecursive(Object node,String... keys){
  if(node==null)return "";java.util.HashSet<String> wanted=new java.util.HashSet<>();for(String k:keys)wanted.add(k.toLowerCase(java.util.Locale.ROOT).replace("_","").replace("-",""));
  if(node instanceof JSONObject){JSONObject o=(JSONObject)node;java.util.Iterator<String> it=o.keys();while(it.hasNext()){String k=it.next();Object v=o.opt(k);String norm=k.toLowerCase(java.util.Locale.ROOT).replace("_","").replace("-","");if(wanted.contains(norm)&&v!=null&&!JSONObject.NULL.equals(v)&&!(v instanceof JSONObject)&&!(v instanceof JSONArray)){String value=String.valueOf(v).trim();if(!value.isEmpty()&&!value.equals("-1"))return value;}}
   java.util.Iterator<String> it2=o.keys();while(it2.hasNext()){Object v=o.opt(it2.next());String found=findStringRecursive(v,keys);if(!found.isEmpty())return found;}
  }else if(node instanceof JSONArray){JSONArray ar=(JSONArray)node;for(int i=0;i<ar.length();i++){String found=findStringRecursive(ar.opt(i),keys);if(!found.isEmpty())return found;}}
  return "";
 }
 private String findValueByKeyContains(Object node,String... fragments){
  if(node==null)return "";if(node instanceof JSONObject){JSONObject o=(JSONObject)node;java.util.Iterator<String> it=o.keys();while(it.hasNext()){String k=it.next();Object v=o.opt(k);String norm=k.toLowerCase(java.util.Locale.ROOT).replace("_","").replace("-","");boolean match=false;for(String f:fragments)if(norm.contains(f.toLowerCase(java.util.Locale.ROOT)))match=true;if(match&&v!=null&&!JSONObject.NULL.equals(v)&&!(v instanceof JSONObject)&&!(v instanceof JSONArray)){String value=String.valueOf(v).trim();if(!value.isEmpty()&&!value.equals("-1"))return value;}}java.util.Iterator<String> it2=o.keys();while(it2.hasNext()){String found=findValueByKeyContains(o.opt(it2.next()),fragments);if(!found.isEmpty())return found;}}else if(node instanceof JSONArray){JSONArray a=(JSONArray)node;for(int i=0;i<a.length();i++){String found=findValueByKeyContains(a.opt(i),fragments);if(!found.isEmpty())return found;}}return "";
 }
 private int findIntRecursive(JSONObject o,String... keys){String v=findStringRecursive(o,keys);try{return (int)Double.parseDouble(v);}catch(Exception e){return -1;}}
 private double findDoubleRecursive(JSONObject o,String... keys){String v=findStringRecursive(o,keys);try{return Double.parseDouble(v);}catch(Exception e){return Double.NaN;}}

 private String formatMetric(String value,String suffix){try{double n=Double.parseDouble(value.replace(",", "."));return (n==(long)n?String.format(java.util.Locale.ROOT,"%.0f",n):String.format(java.util.Locale.ROOT,"%.2f",n))+suffix;}catch(Exception e){return value+suffix;}}
 private double firstDouble(JSONObject j,String... keys){for(String k:keys){Object v=j.opt(k);if(v instanceof Number)return ((Number)v).doubleValue();if(v instanceof String)try{return Double.parseDouble((String)v);}catch(Exception ignored){}}return Double.NaN;}
 private int firstInt(JSONObject j,String... keys){for(String k:keys){Object v=j.opt(k);if(v instanceof Number)return ((Number)v).intValue();if(v instanceof String)try{return (int)Double.parseDouble((String)v);}catch(Exception ignored){}}return -1;}
 private String firstString(JSONObject j,String... keys){for(String k:keys){Object v=j.opt(k);if(v!=null&&!JSONObject.NULL.equals(v)){String s=String.valueOf(v);if(!s.isEmpty()&&!s.equals("-1"))return s;}}return "";}
 private void openDataActFile(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("application/json");startActivityForResult(i,4102);}
 @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){super.onActivityResult(requestCode,resultCode,data);if(requestCode!=4102||resultCode!=RESULT_OK||data==null||data.getData()==null)return;try(java.io.InputStream in=getContentResolver().openInputStream(data.getData())){java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();byte[] buf=new byte[8192];int n;while((n=in.read(buf))>0)out.write(buf,0,n);JSONObject json=new JSONObject(out.toString("UTF-8"));String value=findDataActValue(json);if(value.isEmpty())throw new Exception("El archivo no contiene un campo reconocible de SOH / battery health.");getSharedPreferences("data_act_vehicle",MODE_PRIVATE).edit().putString("soh",value).apply();if(batterySoh!=null)batterySoh.setText("SOH · "+value);toast("JSON Data Act leído. SOH encontrado: "+value);}catch(Exception e){toast("No se pudo leer el SOH: "+(e.getMessage()==null?"archivo no válido":e.getMessage()));}}
 private String getDataActSoh(){return getSharedPreferences("data_act_vehicle",MODE_PRIVATE).getString("soh","Pendiente de importar JSON Data Act");}
 private String findDataActValue(Object node){if(node instanceof JSONObject){JSONObject o=(JSONObject)node;java.util.Iterator<String> it=o.keys();while(it.hasNext()){String k=it.next();Object v=o.opt(k);String key=k.toLowerCase(java.util.Locale.ROOT).replace("_","").replace("-","");if((key.equals("soh")||key.contains("stateofhealth")||key.contains("batteryhealth")||key.equals("sohvalue")||key.equals("sohblms"))&&v!=null&&!JSONObject.NULL.equals(v)){if(v instanceof JSONObject||v instanceof JSONArray){String nested=findDataActValue(v);if(!nested.isEmpty())return nested;}else if(v instanceof Number||v instanceof String){String value=String.valueOf(v);return value+(value.matches("[0-9]+([.][0-9]+)?")?" %":"");}}if(v instanceof JSONObject||v instanceof JSONArray){String nested=findDataActValue(v);if(!nested.isEmpty())return nested;}}}else if(node instanceof JSONArray){JSONArray ar=(JSONArray)node;for(int i=0;i<ar.length();i++){String v=findDataActValue(ar.opt(i));if(!v.isEmpty())return v;}}return "";}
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
 private void confirmChargeAction(boolean start){
  if(!api.isLinked()){loginDialog();return;}
  new AlertDialog.Builder(this)
   .setTitle(start?"Iniciar carga":"Pausar carga")
   .setMessage(start?"¿Enviar a Dacia la orden para reanudar la carga? Comprueba que el cable esté conectado.":"¿Enviar a Dacia la orden para pausar la carga?")
   .setNegativeButton("Cancelar",null)
   .setPositiveButton("Confirmar",(d,w)->run(
    ()->start?api.chargeStart():api.chargeStop(),
    result->new AlertDialog.Builder(this).setTitle("Respuesta de Dacia").setMessage(result).setPositiveButton("Aceptar",null).show()
   )).show();
 }
 private void confirmAction(boolean start){
  if(!api.isLinked()){loginDialog();return;}
  new AlertDialog.Builder(this).setTitle(start?"Encender climatización":"Detener climatización").setMessage(start?"¿Enviar ahora la orden real a tu Dacia Spring a "+targetTemperature+" °C?":"¿Enviar la orden para detener la climatización?").setNegativeButton("Cancelar",null).setPositiveButton("Confirmar",(d,w)->run(()->sendClimateAction(start),res->{if(start){climatePolling=true;checkClimateAfterCommand(0);}else{climatePolling=false;climateHandler.removeCallbacks(climatePoll);setFanRunning(false);}toast(res);})).show();
 }
 private void refreshClimateInitial(){io.execute(()->{try{JSONObject hv=api.hvacStatus();JSONObject attrs=nestedAttributes(hv);if(attrs==null)attrs=hv;String state=findStringRecursive(attrs,"hvacStatus","status","climateStatus");boolean on=state.equalsIgnoreCase("on")||state.equalsIgnoreCase("running")||state.equals("1")||state.equalsIgnoreCase("active");runOnUiThread(()->{setFanRunning(on);if(on){climatePolling=true;climateHandler.removeCallbacks(climatePoll);climateHandler.postDelayed(climatePoll,5000);}});}catch(Exception ignored){}});}
 private void checkClimateAfterCommand(int attempt){io.execute(()->{try{JSONObject hv=api.hvacStatus();JSONObject attrs=nestedAttributes(hv);if(attrs==null)attrs=hv;String state=findStringRecursive(attrs,"hvacStatus","status","climateStatus");boolean on=state.equalsIgnoreCase("on")||state.equalsIgnoreCase("running")||state.equals("1")||state.equalsIgnoreCase("active");runOnUiThread(()->{setFanRunning(on);if(on){climatePolling=true;climateHandler.removeCallbacks(climatePoll);climateHandler.postDelayed(climatePoll,5000);}else if(attempt<4){climateHandler.postDelayed(()->checkClimateAfterCommand(attempt+1),3000);}else{climatePolling=false;showClimateError("Dacia ha aceptado la orden, pero no confirma que la climatización esté encendida. Comprueba el vehículo y vuelve a intentarlo.");}});}catch(Exception e){runOnUiThread(()->{climatePolling=false;setFanRunning(false);showClimateError("No se pudo confirmar el encendido de la climatización. "+(e.getMessage()==null?"":e.getMessage()));});}});}
 private void setFanRunning(boolean running){if(fanIcon==null||fanState==null)return;if(running){if(fanRotation==null){fanRotation=new android.view.animation.RotateAnimation(0,360,android.view.animation.Animation.RELATIVE_TO_SELF,.5f,android.view.animation.Animation.RELATIVE_TO_SELF,.5f);fanRotation.setDuration(850);fanRotation.setRepeatCount(android.view.animation.Animation.INFINITE);fanRotation.setInterpolator(new android.view.animation.LinearInterpolator());}if(fanIcon.getAnimation()==null)fanIcon.startAnimation(fanRotation);fanIcon.setTextColor(green);fanState.setText("VENTILANDO");fanState.setTextColor(green);}else{fanIcon.clearAnimation();fanIcon.setTextColor(muted);fanState.setText("APAGADO");fanState.setTextColor(muted);}}
 private void showClimateError(String message){new AlertDialog.Builder(this).setTitle("CLIMATIZACIÓN NO CONFIRMADA").setMessage(message).setPositiveButton("Aceptar",null).show();}
 private void loadScheduleSettings(){boolean[] saved=ScheduleStore.getDays(this);System.arraycopy(saved,0,days,0,7);hour=ScheduleStore.getHour(this);minute=ScheduleStore.getMinute(this);targetTemperature=ScheduleStore.getTemperature(this);}
 private void temperatureDialog(){NumberPicker picker=new NumberPicker(this);picker.setMinValue(16);picker.setMaxValue(30);picker.setValue(targetTemperature);new AlertDialog.Builder(this).setTitle("Temperatura objetivo").setMessage("Selecciona la temperatura de climatización (16–30 °C). Se enviará a Dacia al encender.").setView(picker).setNegativeButton("Cancelar",null).setPositiveButton("Guardar",(d,w)->{targetTemperature=picker.getValue();HistoryStore.add(this,"CLIMATIZACIÓN","Temperatura objetivo ajustada a "+targetTemperature+" °C");render();}).show();}
 private String sendClimateAction(boolean start)throws Exception{String result=start?ClimateActions.start(api,targetTemperature):api.hvacStop();HistoryStore.add(this,"CLIMATIZACIÓN",result+(start?" · "+targetTemperature+" °C":""));return result;}
 private void historyPage(LinearLayout body){sectionCard(body,"HISTORIAL DE ACTIVIDAD","Órdenes y cambios guardados en este dispositivo");JSONArray items=HistoryStore.get(this);if(items.length()==0)body.addView(infoCard("Todavía no hay actividad","Las órdenes enviadas y los cambios de programación aparecerán aquí."));for(int i=items.length()-1;i>=0;i--){JSONObject item=items.optJSONObject(i);if(item!=null){LinearLayout c=card();body.addView(c);c.addView(text(item.optString("title","ACTIVIDAD"),12,orange,true));c.addView(text(item.optString("detail",""),12,white,false));c.addView(text(item.optString("time",""),9,muted,false));}}Button clear=secondary("BORRAR HISTORIAL LOCAL");body.addView(clear);clear.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Borrar historial").setMessage("Se eliminará el historial guardado en este teléfono.").setNegativeButton("Cancelar",null).setPositiveButton("Borrar",(d,w)->{HistoryStore.clear(this);render();}).show());}
 private void saveSchedule(){
  if(!api.isLinked()){loginDialog();return;}
  if(Build.VERSION.SDK_INT>=31){AlarmManager am=(AlarmManager)getSystemService(ALARM_SERVICE);if(!am.canScheduleExactAlarms()){startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));toast("Autoriza las alarmas exactas y vuelve a guardar.");return;}}
  ScheduleStore.save(this,days,hour,minute,targetTemperature);HistoryStore.add(this,"PROGRAMACIÓN",String.format("Guardada · %02d:%02d · %d °C",hour,minute,targetTemperature));toast("Programación semanal guardada.");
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
 @Override protected void onDestroy(){climatePolling=false;climateHandler.removeCallbacksAndMessages(null);super.onDestroy();io.shutdown();}
}
