package com.breyde.spring;
import org.json.JSONObject;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Sends a real HVAC command through the authenticated Dacia client session. */
public final class ClimateActions {
 private ClimateActions(){}
 public static String start(RenaultApi api,int temperature)throws Exception{
  if(temperature<16||temperature>30)throw new Exception("La temperatura debe estar entre 16 y 30 °C.");
  Method ensure=RenaultApi.class.getDeclaredMethod("ensure");ensure.setAccessible(true);ensure.invoke(api);
  Field accountField=RenaultApi.class.getDeclaredField("account");accountField.setAccessible(true);
  Field vinField=RenaultApi.class.getDeclaredField("vin");vinField.setAccessible(true);
  String account=(String)accountField.get(api),vin=(String)vinField.get(api);
  Method enc=RenaultApi.class.getDeclaredMethod("enc",String.class);enc.setAccessible(true);
  String accountId=(String)enc.invoke(null,account),vehicleId=(String)enc.invoke(null,vin);
  JSONObject attrs=new JSONObject().put("action","start").put("targetTemperature",temperature);
  JSONObject body=new JSONObject().put("data",new JSONObject().put("type","HvacStart").put("attributes",attrs));
  Method post=RenaultApi.class.getDeclaredMethod("post",String.class,String.class,JSONObject.class);post.setAccessible(true);
  String path="/accounts/"+accountId+"/kamereon/kca/car-adapter/v1/cars/"+vehicleId+"/actions/hvac-start?country=ES";
  post.invoke(api,"https://api-wired-prod-1-euw1.wrd-aws.com/commerce/v1",path,body);
  return "Orden de climatización enviada a Dacia a "+temperature+" °C.";
 }
}