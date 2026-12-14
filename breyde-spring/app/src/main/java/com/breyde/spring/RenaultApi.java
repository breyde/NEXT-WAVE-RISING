package com.breyde.spring;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.security.crypto.EncryptedSharedPreferences;
import androidx.security.crypto.MasterKey;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

public final class RenaultApi {
  private static final String G="https://accounts.eu1.gigya.com";
  private static final String K="https://api-wired-prod-1-euw1.wrd-aws.com";
  private static final String M="https://apis.renault.com";
  private static final String GA="3_VgdkgtIRH3AdHvJm-cjV2ug2EFE0lxt0IJzMC4MFqZjFpn_GYFXVdNZ19L7wZX0N";
  private static final String KA="YjkKtHmGfaceeuExUDKGxrLZGGvtVS0J";
  private final Context c;
  private String gmid="",ucid="",reg="",assertion="",phv="",login="",password="";
  private String jwt="",account="",vin="",gigyaToken="",model="Dacia Spring";

  public RenaultApi(Context c){this.c=c.getApplicationContext();load();}
  private SharedPreferences prefs() throws Exception {
    MasterKey m=new MasterKey.Builder(c).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build();
    return EncryptedSharedPreferences.create(c,"renault_secure",m,
      EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
      EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM);
  }
  private void load(){try{
    SharedPreferences p=prefs();login=p.getString("login","");gmid=p.getString("gmid","");
    ucid=p.getString("ucid","");account=p.getString("account","");vin=p.getString("vin","");
    gigyaToken=p.getString("gigyaToken","");model=p.getString("model","Dacia Spring");
  }catch(Exception ignored){}}
  private void save(){try{prefs().edit().putString("login",login).putString("gmid",gmid)
    .putString("ucid",ucid).putString("account",account).putString("vin",vin)
    .putString("gigyaToken",gigyaToken).putString("model",model).apply();}catch(Exception ignored){}}
  public boolean isLinked(){return !account.isEmpty()&&!vin.isEmpty()&&!gigyaToken.isEmpty();}
  public String vehicle(){return model+(vin.isEmpty()?"":" · "+mask(vin));}
  public String vehicleId(){return vin;}
  private static String enc(String s)throws Exception{return URLEncoder.encode(s,"UTF-8");}
  private JSONObject req(String method,String url,String body,boolean form)throws Exception{
    HttpURLConnection x=(HttpURLConnection)new URL(url).openConnection();
    x.setRequestMethod(method);x.setConnectTimeout(18000);x.setReadTimeout(22000);
    if(url.startsWith(K)){x.setRequestProperty("apikey",KA);if(!jwt.isEmpty())x.setRequestProperty("x-gigya-id_token",jwt);x.setRequestProperty("Content-type","application/vnd.api+json");}
    else if(url.startsWith(M)){x.setRequestProperty("apikey",KA);if(!jwt.isEmpty())x.setRequestProperty("x-gigya-id_token",jwt);x.setRequestProperty("Content-Type","application/json");}
    else if(form)x.setRequestProperty("Content-Type","application/x-www-form-urlencoded");
    if(!gmid.isEmpty())x.setRequestProperty("Cookie","gmid="+gmid+(ucid.isEmpty()?"":"; ucid="+ucid));
    if(body!=null){x.setDoOutput(true);try(OutputStream os=x.getOutputStream()){os.write(body.getBytes(StandardCharsets.UTF_8));}}
    int code=x.getResponseCode();
    java.util.List<String> cookies=x.getHeaderFields().get("Set-Cookie");
    if(cookies!=null)for(String ck:cookies){if(ck.startsWith("gmid="))gmid=ck.substring(5,ck.indexOf(";")>0?ck.indexOf(";"):ck.length());if(ck.startsWith("ucid="))ucid=ck.substring(5,ck.indexOf(";")>0?ck.indexOf(";"):ck.length());}
    InputStream in=code>=400?x.getErrorStream():x.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream();
    if(in!=null){byte[] b=new byte[4096];int n;while((n=in.read(b))>0)out.write(b,0,n);}
    String raw=out.toString("UTF-8");x.disconnect();
    if(code>=400)throw new Exception("Dacia respondió HTTP "+code+": "+raw);
    JSONObject j; String trimmed=raw==null?"":raw.trim(); if(trimmed.isEmpty()){j=new JSONObject();}else if(trimmed.startsWith("[")){j=new JSONObject().put("data",new JSONArray(trimmed));}else{j=new JSONObject(trimmed);} int e=j.optInt("errorCode",0);
    if(e>0)throw new ApiError(e,j.optString("errorDetails"),j.optString("regToken"));return j;
  }
  private String form(String... a)throws Exception{StringBuilder b=new StringBuilder();for(int i=0;i<a.length;i+=2){if(b.length()>0)b.append("&");b.append(enc(a[i])).append("=").append(enc(a[i+1]));}return b.toString();}
  private JSONObject get(String base,String path)throws Exception{return req("GET",base+path,null,false);}
  private JSONObject post(String base,String path,JSONObject j)throws Exception{return req("POST",base+path,j.toString(),false);}
  private void ensure()throws Exception{
    if(!isLinked())throw new Exception("La cuenta My Dacia no está vinculada. Entra en Cuenta y vuelve a vincularla.");
    JSONObject t=req("POST",G+"/accounts.getJWT",form("ApiKey",GA,"login_token",gigyaToken,
      "fields","data.personId,data.gigyaDataCenter","expiration","900"),true);
    jwt=t.optString("id_token","");
    if(jwt.isEmpty())throw new Exception("Dacia no ha renovado la sesión. Vuelve a vincular My Dacia.");
  }
  public String login(String email,String pass)throws Exception{
    login=email;password=pass;get(G,"/accounts.webSdkBootstrap?APIKey="+GA);
    JSONObject r;
    try{r=req("POST",G+"/accounts.login",form("ApiKey",GA,"loginID",email,"password",pass),true);}
    catch(ApiError e){if(e.code==403101){reg=e.reg;JSONObject t=get(G,"/accounts.tfa.initTFA?APIKey="+GA+"&regToken="+enc(reg)+"&provider=gigyaEmail&mode=verify");assertion=t.optString("gigyaAssertion");JSONObject em=get(G,"/accounts.tfa.email.getEmails?APIKey="+GA+"&gigyaAssertion="+enc(assertion));JSONArray arr=em.optJSONArray("emails");if(arr==null||arr.length()==0)throw new Exception("Dacia no ofrece correo para verificar la cuenta.");String id=arr.getJSONObject(0).optString("id");JSONObject sent=get(G,"/accounts.tfa.email.sendVerificationCode?APIKey="+GA+"&gigyaAssertion="+enc(assertion)+"&emailID="+enc(id));phv=sent.optString("phvToken");return "CODE:"+arr.getJSONObject(0).optString("obfuscated","correo registrado");}throw e;}
    acceptLogin(r);return connect();
  }
  public String verifyCode(String code)throws Exception{
    JSONObject v=get(G,"/accounts.tfa.email.completeVerification?APIKey="+GA+"&gigyaAssertion="+enc(assertion)+"&phvToken="+enc(phv)+"&code="+enc(code));
    get(G,"/accounts.tfa.finalizeTFA?APIKey="+GA+"&gigyaAssertion="+enc(assertion)+"&providerAssertion="+enc(v.optString("providerAssertion"))+"&regToken="+enc(reg)+"&tempDevice=false");
    JSONObject r=req("POST",G+"/accounts.login",form("ApiKey",GA,"loginID",login,"password",password),true);
    acceptLogin(r);return connect();
  }
  private void acceptLogin(JSONObject r)throws Exception{
    JSONObject si=r.optJSONObject("sessionInfo");if(si==null)throw new Exception("Dacia no devolvió sesión de acceso.");
    gigyaToken=si.optString("cookieValue");if(gigyaToken.isEmpty())throw new Exception("Sesión de Dacia vacía.");
    JSONObject a=req("POST",G+"/accounts.getAccountInfo",form("ApiKey",GA,"login_token",gigyaToken),true);
    String person=a.getJSONObject("data").getString("personId");
    JSONObject t=req("POST",G+"/accounts.getJWT",form("ApiKey",GA,"login_token",gigyaToken,"fields","data.personId,data.gigyaDataCenter","expiration","900"),true);
    jwt=t.getString("id_token");
    JSONObject p=get(K+"/commerce/v1","/persons/"+enc(person)+"?country=ES");JSONArray ac=p.optJSONArray("accounts");
    if(ac==null){JSONObject pd=p.optJSONObject("data");if(pd!=null){JSONObject attrs=pd.optJSONObject("attributes");if(attrs!=null)ac=attrs.optJSONArray("accounts");if(ac==null)ac=pd.optJSONArray("accounts");}}
    if(ac==null||ac.length()==0)throw new Exception("Dacia ha validado la cuenta, pero no ha devuelto contratos accesibles.");
    StringBuilder ids=new StringBuilder();for(int i=0;i<ac.length();i++){JSONObject item=ac.optJSONObject(i);String id=item==null?"":item.optString("accountId","");if(!id.isEmpty()){if(ids.length()>0)ids.append(",");ids.append(id);}}
    if(ids.length()==0)throw new Exception("Dacia no ha devuelto identificadores de cuenta de vehículo.");
    account=ids.toString();save();
  }
  private String connect()throws Exception{
    String foundAccount="",foundVin="",foundModel="";String lastError="";
    for(String accountId:account.split(",")){if(accountId.isEmpty())continue;try{
      JSONObject cars=get(K+"/commerce/v1","/accounts/"+enc(accountId)+"/vehicles?country=ES");JSONArray links=cars.optJSONArray("vehicleLinks");
      if(links==null){JSONObject data=cars.optJSONObject("data");if(data!=null){JSONObject attrs=data.optJSONObject("attributes");if(attrs!=null)links=attrs.optJSONArray("vehicleLinks");if(links==null)links=data.optJSONArray("vehicleLinks");}}
      if(links==null)continue;
      for(int i=0;i<links.length();i++){JSONObject l=links.optJSONObject(i);if(l==null)continue;JSONObject d=l.optJSONObject("vehicleDetails");String candidate=l.optString("vin","");if(candidate.isEmpty()&&d!=null)candidate=d.optString("vin","");if(candidate.isEmpty())continue;String label="";if(d!=null){JSONObject m=d.optJSONObject("model");if(m!=null)label=m.optString("label","");}
        if(foundVin.isEmpty()||label.toLowerCase().contains("spring")){foundAccount=accountId;foundVin=candidate;foundModel=label;}
        if(label.toLowerCase().contains("spring"))break;
      }
      if(!foundVin.isEmpty()&&foundModel.toLowerCase().contains("spring"))break;
    }catch(Exception e){lastError=e.getMessage();}}
    if(foundVin.isEmpty()){if(!lastError.isEmpty())throw new Exception("Dacia aceptó la cuenta, pero falló la consulta de vehículos: "+lastError);throw new Exception("La cuenta My Dacia está validada, pero Dacia no ha devuelto vehículos en sus contratos.");}
    account=foundAccount;vin=foundVin;
    JSONObject detail=get(K+"/commerce/v1","/accounts/"+enc(account)+"/vehicles/"+enc(vin)+"/details?country=ES");
    JSONObject modelObj=detail.optJSONObject("model");if(modelObj==null){JSONObject data=detail.optJSONObject("data");if(data!=null){JSONObject attrs=data.optJSONObject("attributes");if(attrs!=null)modelObj=attrs.optJSONObject("model");}}
    model=modelObj==null?(foundModel.isEmpty()?"Dacia Spring":foundModel):modelObj.optString("label",foundModel.isEmpty()?"Dacia Spring":foundModel);
    save();return "Conectado · "+model+" · "+mask(vin);
  }
  public JSONObject batteryStatus()throws Exception{
    ensure();
    return get(K+"/commerce/v1","/accounts/"+enc(account)+"/kamereon/kca/car-adapter/v1/cars/"+enc(vin)+"/battery-status?country=ES");
  }
  public JSONObject cockpitStatus()throws Exception{
    ensure();
    return get(K+"/commerce/v1","/accounts/"+enc(account)+"/kamereon/kca/car-adapter/v1/cars/"+enc(vin)+"/cockpit?country=ES");
  }
  public JSONObject vehicleDetails()throws Exception{
    ensure();
    return get(K+"/commerce/v1","/accounts/"+enc(account)+"/vehicles/"+enc(vin)+"/details?country=ES");
  }
  // Consulta online de contratos, garantías y servicios vinculados al vehículo.
  // Endpoint observado en My Dacia / Kamereon; la disponibilidad depende de la cuenta y del vehículo.
  public JSONObject vehicleContracts() throws Exception {
    ensure();
    return get(K+"/commerce/v1","/accounts/"+enc(account)+"/vehicles/"+enc(vin)+"/contracts?country=ES&locale=es_ES&brand=DACIA&connectedServicesContracts=true&warranty=true&warrantyMaintenanceContracts=true");
  }

  // Dacia Spring: carga remota mediante el endpoint KCM pause/resume.
  public String chargeStart() throws Exception {
    ensure();
    JSONObject body=new JSONObject().put("data",new JSONObject().put("type","ChargePauseResume").put("attributes",new JSONObject().put("action","resume")));
    JSONObject result=post(K+"/commerce/v1","/accounts/"+enc(account)+"/kamereon/kcm/v1/vehicles/"+enc(vin)+"/charge/pause-resume?country=ES",body);
    return "Dacia ha aceptado la orden de reanudar la carga. Respuesta: "+result.toString();
  }
  public String chargeStop() throws Exception {
    ensure();
    JSONObject body=new JSONObject().put("data",new JSONObject().put("type","ChargePauseResume").put("attributes",new JSONObject().put("action","pause")));
    JSONObject result=post(K+"/commerce/v1","/accounts/"+enc(account)+"/kamereon/kcm/v1/vehicles/"+enc(vin)+"/charge/pause-resume?country=ES",body);
    return "Dacia ha aceptado la orden de pausar la carga. Respuesta: "+result.toString();
  }

  public String hvacStart()throws Exception{return hvacStart(20);}
  public String hvacStart(int temperature)throws Exception{
    ensure();if(temperature<16||temperature>30)throw new Exception("La temperatura debe estar entre 16 y 30 °C.");
    JSONObject attrs=new JSONObject().put("action","start").put("targetTemperature",temperature);
    JSONObject body=new JSONObject().put("data",new JSONObject().put("type","HvacStart").put("attributes",attrs));
    post(K+"/commerce/v1","/accounts/"+enc(account)+"/kamereon/kca/car-adapter/v1/cars/"+enc(vin)+"/actions/hvac-start?country=ES",body);
    return "Orden de climatización enviada a Dacia a "+temperature+" °C.";
  }
  public JSONObject hvacStatus()throws Exception{ensure();return get(K+"/commerce/v1","/accounts/"+enc(account)+"/kamereon/kca/car-adapter/v1/cars/"+enc(vin)+"/hvac-status?country=ES");}
  public String hvacStop()throws Exception{
    ensure();JSONObject attrs=new JSONObject().put("action","stop");
    JSONObject body=new JSONObject().put("data",new JSONObject().put("type","HvacStop").put("attributes",attrs));
    post(K+"/commerce/v1","/accounts/"+enc(account)+"/kamereon/kca/car-adapter/v1/cars/"+enc(vin)+"/actions/hvac-stop?country=ES",body);
    return "Orden para detener la climatización enviada a Dacia.";
  }

  // Consultas de solo lectura del gateway myr observado en la aplicación oficial My Dacia.
  // Su disponibilidad depende del modelo, país y contratos; no se fuerza ninguna autorización.
  public JSONObject myrSnapshot() throws Exception {
    ensure();
    JSONObject out=new JSONObject();
    String base="/myr/api/v1/accounts/"+enc(account)+"/vehicles/"+enc(vin);
    capture(out,"myrDashboard",()->get(M,base+"/dashboard?country=ES&type=HEV&paired=true"));
    capture(out,"myrConnectedVehicles",()->get(M,"/myr/api/v1/accounts/"+enc(account)+"/connected-vehicles?vin="+enc(vin)+"&country=ES"));
    capture(out,"myrRemotes",()->get(M,base+"/remotes?country=ES"));
    capture(out,"myrStateRequest",()->{
      JSONObject details=vehicleDetails();
      String delivery=findScalar(details,"deliveryDate","inServiceDate","firstRegistrationDate","registrationDate","registrationDateTime");
      if(delivery.length()>=10)delivery=delivery.substring(0,10);
      if(!delivery.matches("\\\\d{4}-\\\\d{2}-\\\\d{2}"))throw new Exception("Dacia no ha facilitado la fecha de puesta en servicio; no se envía /state sin ese dato.");
      JSONArray ids=new JSONArray().put(202).put(345).put(831).put(820).put(204);
      JSONObject body=new JSONObject().put("uidveh",ids).put("deliveryDate",delivery);
      return req("POST",M+base+"/state?country=ES",body.toString(),false);
    });
    return out;
  }
  private String findScalar(Object node,String... keys){
    if(node==null)return "";
    if(node instanceof JSONObject){JSONObject o=(JSONObject)node;for(String key:keys){String value=o.optString(key,"");if(!value.isEmpty()&&!"null".equals(value))return value;}java.util.Iterator<String> it=o.keys();while(it.hasNext()){String value=findScalar(o.opt(it.next()),keys);if(!value.isEmpty())return value;}}
    else if(node instanceof JSONArray){JSONArray a=(JSONArray)node;for(int i=0;i<a.length();i++){String value=findScalar(a.opt(i),keys);if(!value.isEmpty())return value;}}
    return "";
  }

  // Consultas documentadas de Kamereon. Cada endpoint se captura por separado:
  // una función no disponible en el contrato no impide leer las demás.
  public JSONObject vehicleSnapshot() throws Exception {
    ensure();
    JSONObject out=new JSONObject();
    capture(out,"myrDashboard",()->get(M,"/myr/api/v1/accounts/"+enc(account)+"/vehicles/"+enc(vin)+"/dashboard?country=ES&type=HEV&paired=true"));
    capture(out,"myrConnectedVehicles",()->get(M,"/myr/api/v1/accounts/"+enc(account)+"/connected-vehicles?vin="+enc(vin)+"&country=ES"));
    capture(out,"myrRemotes",()->get(M,"/myr/api/v1/accounts/"+enc(account)+"/vehicles/"+enc(vin)+"/remotes?country=ES"));
    capture(out,"myrStateRequest",()->{
      JSONObject details=vehicleDetails();String delivery=findScalar(details,"deliveryDate","inServiceDate","firstRegistrationDate","registrationDate","registrationDateTime");
      if(delivery.length()>=10)delivery=delivery.substring(0,10);
      if(!delivery.matches("\\\\d{4}-\\\\d{2}-\\\\d{2}"))throw new Exception("Dacia no ha facilitado la fecha de puesta en servicio; no se envía /state sin ese dato.");
      JSONObject body=new JSONObject().put("uidveh",new JSONArray().put(202).put(345).put(831).put(820).put(204)).put("deliveryDate",delivery);
      return req("POST",M+"/myr/api/v1/accounts/"+enc(account)+"/vehicles/"+enc(vin)+"/state?country=ES",body.toString(),false);
    });
    capture(out,"batteryStatus",()->get(K+"/commerce/v1","/accounts/"+enc(account)+"/kamereon/kca/car-adapter/v1/cars/"+enc(vin)+"/battery-status?country=ES"));
    capture(out,"hvacStatus",()->get(K+"/commerce/v1","/accounts/"+enc(account)+"/kamereon/kca/car-adapter/v1/cars/"+enc(vin)+"/hvac-status?country=ES"));
    capture(out,"charges",()->get(K+"/commerce/v1","/accounts/"+enc(account)+"/kamereon/kca/car-adapter/v1/cars/"+enc(vin)+"/charges?country=ES&start="+enc(chargeStartDate())+"&end="+enc(chargeEndDate())));
    capture(out,"chargeHistory",()->get(K+"/commerce/v1","/accounts/"+enc(account)+"/kamereon/kca/car-adapter/v1/cars/"+enc(vin)+"/charge-history?country=ES&type=day&start="+enc(chargeStartDate())+"&end="+enc(chargeEndDate())));
    capture(out,"cockpit",()->get(K+"/commerce/v1","/accounts/"+enc(account)+"/kamereon/kca/car-adapter/v1/cars/"+enc(vin)+"/cockpit?country=ES"));
    capture(out,"location",()->get(K+"/commerce/v1","/accounts/"+enc(account)+"/kamereon/kca/car-adapter/v1/cars/"+enc(vin)+"/location?country=ES"));
    capture(out,"lockStatus",()->get(K+"/commerce/v1","/accounts/"+enc(account)+"/kamereon/kca/car-adapter/v1/cars/"+enc(vin)+"/lock-status?country=ES"));
    capture(out,"tyrePressure",()->get(K+"/commerce/v1","/accounts/"+enc(account)+"/kamereon/kca/car-adapter/v1/cars/"+enc(vin)+"/pressure?country=ES"));
    capture(out,"contracts",()->get(K+"/commerce/v1","/accounts/"+enc(account)+"/vehicles/"+enc(vin)+"/contracts?country=ES&locale=es_ES&brand=DACIA&connectedServicesContracts=true&warranty=true&warrantyMaintenanceContracts=true"));
    capture(out,"maintenanceHistory",()->get(K+"/commerce/v1","/accounts/"+enc(account)+"/kamereon/kca/car-adapter/v1/cars/"+enc(vin)+"/maintenance-history?country=ES"));
    capture(out,"upcomingMaintenance",()->get(K+"/commerce/v1","/accounts/"+enc(account)+"/kamereon/kca/car-adapter/v1/cars/"+enc(vin)+"/upcoming-maintenance?country=ES"));
    capture(out,"maintenanceBooklet",()->get(K+"/commerce/v1","/accounts/"+enc(account)+"/kamereon/kca/car-adapter/v1/cars/"+enc(vin)+"/digital-maintenance-booklet?country=ES"));
    capture(out,"batteryCertificate",()->get(K+"/commerce/v1","/accounts/"+enc(account)+"/kamereon/kca/car-adapter/v1/cars/"+enc(vin)+"/batteries-certificates?country=ES"));
    return out;
  }
  private String chargeStartDate() { java.util.Calendar c=java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")); c.add(java.util.Calendar.DAY_OF_YEAR,-90); java.text.SimpleDateFormat f=new java.text.SimpleDateFormat("yyyy-MM-dd",java.util.Locale.ROOT); f.setTimeZone(java.util.TimeZone.getTimeZone("UTC")); return f.format(c.getTime()); }
  private String chargeEndDate() { java.text.SimpleDateFormat f=new java.text.SimpleDateFormat("yyyy-MM-dd",java.util.Locale.ROOT); f.setTimeZone(java.util.TimeZone.getTimeZone("UTC")); return f.format(new java.util.Date()); }
  private interface JsonCall { JSONObject run() throws Exception; }
  private void capture(JSONObject out,String name,JsonCall call) {
    try { out.put(name,new JSONObject().put("available",true).put("response",call.run())); }
    catch(Exception e) { try { out.put(name,new JSONObject().put("available",false).put("error",e.getMessage()==null?"Error de consulta":e.getMessage())); } catch(Exception ignored){} }
  }
  public String hornOrLights(String target) throws Exception {
    ensure();
    if(!"horn".equals(target)&&!"lights".equals(target))throw new Exception("Orden no admitida.");
    JSONObject attrs=new JSONObject().put("action","start").put("target",target);
    JSONObject body=new JSONObject().put("data",new JSONObject().put("type","HornLights").put("attributes",attrs));
    JSONObject result=post(K+"/commerce/v1","/accounts/"+enc(account)+"/kamereon/kca/car-adapter/v1/cars/"+enc(vin)+"/actions/horn-lights?country=ES",body);
    return "Dacia ha aceptado la orden de "+("horn".equals(target)?"claxon":"luces")+". Respuesta: "+result.toString();
  }
  private String mask(String v){return v.length()>6?"••••••"+v.substring(v.length()-6):v;}
  private static final class ApiError extends Exception{
    final int code;final String reg;ApiError(int code,String detail,String reg){super("Error de autenticación Dacia ("+code+"): "+detail);this.code=code;this.reg=reg;}
  }
}