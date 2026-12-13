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
  private static final String G="https://accounts.eu1.gigya.com", K="https://api-wired-prod-1-euw1.wrd-aws.com";
  private static final String GA="3_VgdkgtIRH3AdHvJm-cjV2ug2EFE0lxt0IJzMC4MFqZjFpn_GYFXVdNZ19L7wZX0N", KA="YjkKtHmGfaceeuExUDKGxrLZGGvtVS0J";
  private final Context c; private String gmid="",ucid="",reg="",assertion="",phv="",login="",password="";
  private String jwt="",account="",vin="",gigyaToken="";
  public RenaultApi(Context c){this.c=c.getApplicationContext();load();}
  private SharedPreferences prefs() throws Exception { MasterKey m=new MasterKey.Builder(c).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(); return EncryptedSharedPreferences.create(c,"renault_secure",m,EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM); }
  private void load(){try{SharedPreferences p=prefs();login=p.getString("login","");gmid=p.getString("gmid","");ucid=p.getString("ucid","");account=p.getString("account","");vin=p.getString("vin","");gigyaToken=p.getString("gigyaToken","");}catch(Exception ignored){}}
  private void save(){try{prefs().edit().putString("login",login).putString("gmid",gmid).putString("ucid",ucid).putString("account",account).putString("vin",vin).putString("gigyaToken",gigyaToken).apply();}catch(Exception ignored){}}
  private static String enc(String s)throws Exception{return URLEncoder.encode(s,"UTF-8");}
  private JSONObject req(String method,String url,String body,boolean form)throws Exception{
    HttpURLConnection x=(HttpURLConnection)new URL(url).openConnection();x.setRequestMethod(method);x.setConnectTimeout(18000);x.setReadTimeout(22000);
    if(url.startsWith(K)){x.setRequestProperty("apikey",KA);x.setRequestProperty("x-gigya-id_token",jwt);x.setRequestProperty("Content-type","application/vnd.api+json");}
    else if(form)x.setRequestProperty("Content-Type","application/x-www-form-urlencoded");
    if(!gmid.isEmpty())x.setRequestProperty("Cookie","gmid="+gmid+"; ucid="+ucid);
    if(body!=null){x.setDoOutput(true);x.getOutputStream().write(body.getBytes(StandardCharsets.UTF_8));}
    int code=x.getResponseCode();java.util.List<String> cookies=x.getHeaderFields().get("Set-Cookie");if(cookies!=null)for(String ck:cookies){if(ck.startsWith("gmid="))gmid=ck.substring(5,ck.indexOf(";")>0?ck.indexOf(";"):ck.length());if(ck.startsWith("ucid="))ucid=ck.substring(5,ck.indexOf(";")>0?ck.indexOf(";"):ck.length());}InputStream in=code>=400?x.getErrorStream():x.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream();if(in!=null){byte[] b=new byte[4096];int n;while((n=in.read(b))>0)out.write(b,0,n);}String raw=out.toString("UTF-8");
    if(code>=400)throw new Exception("Dacia respondió HTTP "+code+": "+raw);
    JSONObject j=new JSONObject(raw);int e=j.optInt("errorCode",0);if(e>0)throw new ApiError(e,j.optString("errorDetails"),j.optString("regToken"));return j;
  }
  private String form(String... a)throws Exception{StringBuilder b=new StringBuilder();for(int i=0;i<a.length;i+=2){if(b.length()>0)b.append("&");b.append(enc(a[i])).append("=").append(enc(a[i+1]));}return b.toString();}
  private JSONObject get(String base,String path)throws Exception{return req("GET",base+path,null,false);}
  private JSONObject post(String base,String path,JSONObject j)throws Exception{return req("POST",base+path,j.toString(),false);}
  public String login(String email,String pass)throws Exception{
    login=email;password=pass;get(G,"/accounts.webSdkBootstrap?APIKey="+GA); // register this Android installation as a remembered Gigya device
    JSONObject r;
    try{r=req("POST",G+"/accounts.login",form("ApiKey",GA,"loginID",email,"password",pass),true);}
    catch(ApiError e){if(e.code==403101){reg=e.reg;JSONObject t=get(G,"/accounts.tfa.initTFA?APIKey="+GA+"&regToken="+enc(reg)+"&provider=gigyaEmail&mode=verify");assertion=t.optString("gigyaAssertion");JSONObject em=get(G,"/accounts.tfa.email.getEmails?APIKey="+GA+"&gigyaAssertion="+enc(assertion));JSONArray arr=em.optJSONArray("emails");if(arr==null||arr.length()==0)throw new Exception("Dacia no ofrece correo para verificar la cuenta.");String id=arr.getJSONObject(0).optString("id");JSONObject sent=get(G,"/accounts.tfa.email.sendVerificationCode?APIKey="+GA+"&gigyaAssertion="+enc(assertion)+"&emailID="+enc(id));phv=sent.optString("phvToken");return "CODE:"+arr.getJSONObject(0).optString("obfuscated","correo registrado");}throw e;}
    acceptLogin(r);return connect();
  }
  public String verifyCode(String code)throws Exception{
    JSONObject v=get(G,"/accounts.tfa.email.completeVerification?APIKey="+GA+"&gigyaAssertion="+enc(assertion)+"&phvToken="+enc(phv)+"&code="+enc(code));
    get(G,"/accounts.tfa.finalizeTFA?APIKey="+GA+"&gigyaAssertion="+enc(assertion)+"&providerAssertion="+enc(v.optString("providerAssertion"))+"&regToken="+enc(reg)+"&tempDevice=false");
    JSONObject r=req("POST",G+"/accounts.login",form("ApiKey",GA,"loginID",login,"password",password),true);acceptLogin(r);return connect();
  }
  private void acceptLogin(JSONObject r)throws Exception{JSONObject si=r.optJSONObject("sessionInfo");if(si==null)throw new Exception("Dacia no devolvió sesión de acceso.");String token=si.optString("cookieValue");gigyaToken=token;if(token.isEmpty())throw new Exception("Sesión de Dacia vacía.");JSONObject a=req("POST",G+"/accounts.getAccountInfo",form("ApiKey",GA,"login_token",token),true);String person=a.getJSONObject("data").getString("personId");JSONObject t=req("POST",G+"/accounts.getJWT",form("ApiKey",GA,"login_token",token,"fields","data.personId,data.gigyaDataCenter","expiration","900"),true);jwt=t.getString("id_token");JSONObject p=get(K+"/commerce/v1","/persons/"+enc(person)+"?country=ES");JSONArray ac=p.optJSONArray("accounts");if(ac==null){JSONObject pd=p.optJSONObject("data");if(pd!=null){JSONObject attrs=pd.optJSONObject("attributes");if(attrs!=null)ac=attrs.optJSONArray("accounts");if(ac==null)ac=pd.optJSONArray("accounts");}}if(ac==null||ac.length()==0)throw new Exception("Dacia ha validado la cuenta, pero no ha devuelto contratos accesibles.");StringBuilder ids=new StringBuilder();for(int i=0;i<ac.length();i++){String id=ac.optJSONObject(i)==null?"":ac.getJSONObject(i).optString("accountId","");if(!id.isEmpty()){if(ids.length()>0)ids.append(",");ids.append(id);}}if(ids.length()==0)throw new Exception("Dacia no ha devuelto identificadores de cuenta de vehículo.");account=ids.toString();save();}
  private String connect()throws Exception{
    String[] accountIds=account.split(",");String foundAccount="",foundVin="",foundModel="";String lastError="";
    for(String accountId:accountIds){if(accountId.isEmpty())continue;try{JSONObject cars=get(K+"/commerce/v1","/accounts/"+enc(accountId)+"/vehicles?country=ES");JSONArray links=cars.optJSONArray("vehicleLinks");if(links==null){JSONObject data=cars.optJSONObject("data");if(data!=null){JSONObject attrs=data.optJSONObject("attributes");if(attrs!=null)links=attrs.optJSONArray("vehicleLinks");if(links==null)links=data.optJSONArray("vehicleLinks");}}if(links==null||links.length()==0)continue;
      for(int i=0;i<links.length();i++){JSONObject l=links.optJSONObject(i);if(l==null)continue;JSONObject d=l.optJSONObject("vehicleDetails");String candidate=l.optString("vin","");if(candidate.isEmpty()&&d!=null)candidate=d.optString("vin","");if(candidate.isEmpty())continue;String label="";if(d!=null){JSONObject m=d.optJSONObject("model");if(m!=null)label=m.optString("label","");}if(foundVin.isEmpty()||label.toLowerCase().contains("spring")){foundAccount=accountId;foundVin=candidate;foundModel=label;}if(label.toLowerCase().contains("spring"))break;}if(!foundVin.isEmpty()&&foundModel.toLowerCase().contains("spring"))break;
    }catch(Exception e){lastError=e.getMessage();}}
    if(foundVin.isEmpty()){if(!lastError.isEmpty())throw new Exception("Dacia aceptó la cuenta, pero falló la consulta de vehículos: "+lastError);throw new Exception("La cuenta My Dacia está validada, pero Dacia no ha devuelto vehículos en ninguno de sus contratos. Kelec puede ver el coche; necesitamos contrastar la respuesta de la API.");}
    account=foundAccount;vin=foundVin;save();JSONObject detail=get(K+"/commerce/v1","/accounts/"+enc(account)+"/vehicles/"+enc(vin)+"/details?country=ES");JSONObject modelObj=detail.optJSONObject("model");String model=modelObj==null?(foundModel.isEmpty()?"Dacia Spring":foundModel):modelObj.optString("label",foundModel.isEmpty()?"Dacia Spring":foundModel);return "Conectado · "+model+" · "+mask(vin);
  }
  private String mask(String v){return v.length()>6?"••••••"+v.substring(v.length()-6):v;}
  public String hvacStart()throws Exception{ensure();JSONObject a=new JSONObject().put("action","start").put("targetTemperature",20);JSONObject body=new JSONObject().put("data",new JSONObject().put("type","HvacStart").put("attributes",a));post(K+"/commerce/v1","/accounts/"+enc(account)+"/kamereon/kca/car-adapter/v1/cars/"+enc(vin)+"/actions/hvac-start?country=ES",body);return "Orden de calefacción enviada a Dacia.";}
  public String hvacStop()throws Exception{ensure();JSONObject a=new JSONObject().put("action","cancel");JSONObject body=new JSONObject().put("data",new JSONObject().put("type","HvacStart").put("attributes",a));post(K+"/commerce/v1","/accounts/"+enc(account)+"/kamereon/kca/car-adapter/v1/cars/"+enc(vin)+"/actions/hvac-start?country=ES",body);return "Orden de parada enviada a Dacia.";}
  private void ensure()throws Exception{if(account.isEmpty()||vin.isEmpty()||gigyaToken.isEmpty())throw new Exception("Primero vincula tu cuenta My Dacia en esta aplicación.");if(jwt.isEmpty()){JSONObject t=req("POST",G+"/accounts.getJWT",form("ApiKey",GA,"login_token",gigyaToken,"fields","data.personId,data.gigyaDataCenter","expiration","900"),true);jwt=t.getString("id_token");}}
  public JSONObject batteryStatus()throws Exception{
    ensure();
    JSONObject response=get(K+"/commerce/v1","/accounts/"+enc(account)+"/kamereon/kca/car-adapter/v2/cars/"+enc(vin)+"/battery-status?country=ES");
    JSONObject data=response.optJSONObject("data");
    if(data==null)throw new Exception("Dacia no devolvió datos de batería.");
    JSONObject attrs=data.optJSONObject("attributes");
    if(attrs==null)throw new Exception("La respuesta de batería no contiene atributos.");
    return new JSONObject().put("attributes",attrs);
  }
  public JSONObject vehicleData(String endpoint)throws Exception{
    ensure();
    String path;
    if(endpoint.equals("alerts")) path="/vehicles/"+enc(vin)+"/alerts";
    else path="/kca/car-adapter/v1/cars/"+enc(vin)+"/"+enc(endpoint);
    JSONObject response=get(K+"/commerce/v1","/accounts/"+enc(account)+"/kamereon"+path+"?country=ES");
    if(endpoint.equals("alerts")) return response;
    JSONObject data=response.optJSONObject("data");
    if(data==null) throw new Exception("Dacia no devolvió datos para "+endpoint+".");
    JSONObject attrs=data.optJSONObject("attributes");
    if(attrs==null) throw new Exception("Dacia no facilitó atributos para "+endpoint+".");
    return attrs;
  }
  public String hornLights(String target)throws Exception{
    ensure();
    if(!target.equals("horn")&&!target.equals("lights")) throw new Exception("Orden no válida.");
    JSONObject attrs=new JSONObject().put("action","start").put("target",target);
    JSONObject body=new JSONObject().put("data",new JSONObject().put("type","HornLights").put("attributes",attrs));
    post(K+"/commerce/v1","/accounts/"+enc(account)+"/kamereon/kca/car-adapter/v1/cars/"+enc(vin)+"/actions/horn-lights?country=ES",body);
    return target.equals("horn")?"Orden de claxon enviada a Dacia.":"Orden de luces enviada a Dacia.";
  }
  public boolean isLinked(){return !account.isEmpty()&&!vin.isEmpty();}
  public String vehicle(){return isLinked()?"Dacia Spring · "+mask(vin):"Sin vincular";}
  private static class ApiError extends Exception{int code;String reg;ApiError(int c,String m,String r){super("Error de autenticación Dacia "+c+": "+m);code=c;reg=r;}}
}