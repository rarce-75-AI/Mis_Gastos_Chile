package cl.rarce.finanzashogar;
import java.util.*;
import java.util.regex.*;
import java.text.Normalizer;
public final class FinanceNoticeParser {
 public static String normalize(String s){return Normalizer.normalize(s,Normalizer.Form.NFD).replaceAll("\\p{M}","").toLowerCase(Locale.ROOT);}
 public static final class Result {
  public final String reason,type; public final long amount; public final boolean transfer;
  Result(String r,String t,long a,boolean f){reason=r;type=t;amount=a;transfer=f;}
 }
 static boolean samePurchase(String source,String otherSource,long amount,long otherAmount,
     String type,String otherType,boolean transfer,boolean otherTransfer,long elapsed,
     String card,String otherCard,String merchant,String otherMerchant){
  if(source.endsWith("Wallet")==otherSource.endsWith("Wallet")||amount!=otherAmount
      ||!type.equals("expense")||!type.equals(otherType)||transfer||otherTransfer
      ||Math.abs(elapsed)>120000)return false;
  if(!card.isEmpty()&&!otherCard.isEmpty()&&!card.equals(otherCard))return false;
  String name=normalize(merchant).replaceAll("[^a-z0-9]+"," ").trim();
  String otherName=normalize(otherMerchant).replaceAll("[^a-z0-9]+"," ").trim();
  if(!name.isEmpty()&&!otherName.isEmpty())return name.equals(otherName);
  return !card.isEmpty()&&card.equals(otherCard);
 }
 static Result reject(String r){return new Result(r,"",0,false);}
 public static Result parse(String raw,String source){
  String t=normalize(raw);
  if(t.matches("(?s).*(\\botp\\b|\\bcodigo\\b|\\bclave\\b|verificacion|rechazad|denegad|pendiente|intento|promocion|descuento|reembols|devolucion|anulad|\\busd\\b|\\beur\\b|us\\$).*"))return reject("excluida");
  boolean income=t.matches("(?s).*(recibiste|abonamos|deposito recibido|transferencia recibida|abono recibido).*");
  boolean transfer=t.matches("(?s).*(transferencia|transferiste|traspaso).*");
  boolean purchase=t.matches("(?s).*(debitamos|compraste|\\bcompra\\b|pagaste|pago realizado|pago aprobado|pago exitoso|pago con|cargo en|cargo por|\\bpaid\\b|\\bpurchase\\b|\\bpayment\\b|pagado|se ha realizado un cargo).*");
  if((source.equals("Google Wallet")||source.equals("Samsung Wallet")) && t.matches("(?s).*\\b(?:debito|credito)\\b.*") && t.matches("(?s).*\\bclp\\s*\\d.*"))purchase=true;
  if(!income&&!purchase&&!transfer)return reject("sin_operacion");
  if(!income&&!purchase&&transfer&&!t.matches("(?s).*(transferiste|transferencia enviada|transferencia realizada|traspaso realizado).*"))return reject("direccion_incierta");
  // Split only at explicitly labeled balance; never count balance as purchase amount.
  t=t.split("\\b(?:saldo(?: disponible| actual| restante)?|cupo(?: disponible)?|available balance)\\s*[:=]?\\s*",2)[0];
  String digits="(?:\\d{1,3}(?:\\.\\d{3})+|\\d{1,3}(?:,\\d{3})+|\\d+)";
  Pattern money=Pattern.compile("(?<!\\w)(?:\\bclp\\s*\\$?|\\$)\\s*("+digits+")(?:,00)?(?![\\d.,])|(?<![\\d.,])("+digits+")\\s*(?:clp|pesos)\\b");
  Matcher m=money.matcher(t);Set<Long> amounts=new LinkedHashSet<>();
  while(m.find()){try{long a=Long.parseLong((m.group(1)!=null?m.group(1):m.group(2)).replace(".","").replace(",",""));if(a>0&&a<=1000000000L)amounts.add(a);else return reject("monto_invalido");}catch(Exception e){return reject("monto_invalido");}}
  if(amounts.isEmpty())return reject("sin_monto");
  if(amounts.size()!=1)return reject("montos_ambiguos");
  return new Result("detectada",income?"income":"expense",amounts.iterator().next(),transfer);
 }
}
