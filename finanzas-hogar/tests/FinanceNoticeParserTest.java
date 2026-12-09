package cl.rarce.finanzashogar;
public class FinanceNoticeParserTest {
 static void expect(String text,String reason,long amount){FinanceNoticeParser.Result r=FinanceNoticeParser.parse(text,"Google Wallet");if(!reason.equals(r.reason)||r.amount!=amount)throw new AssertionError(reason+" expected, got "+r.reason+" "+r.amount);}
 public static void main(String[] args){
  expect("Compra realizada por $12.990","detectada",12990);
  expect("Compra $12.990\nSaldo disponible: $80.000","detectada",12990);
  expect("Pago aprobado\nCLP 4500\nPago aprobado CLP 4500","detectada",4500);
  expect("Pagaste 3.990 pesos","detectada",3990);
  expect("Payment $2.500","detectada",2500);
  expect("Compra $10.000 y $20.000","montos_ambiguos",0);
  expect("Compra rechazada $10.000","excluida",0);
  expect("Código de compra $10.000","excluida",0);
  expect("Compra USD $10.000","excluida",0);
  expect("Saldo disponible $100.000","sin_operacion",0);
  expect("Transferencia $12.000","direccion_incierta",0);
  expect("Compra $12.990,50","sin_monto",0);
  expect("Compraste $700 en SABA\nCon tu Débito Banco Falabella.","detectada",700);
  expect("SABA ESTACIONAMIENTOS\nCLP 700 con Debito Falabella\n••9508","detectada",700);
  expect("Compra rechazada CLP 700 con débito","excluida",0);
  expect("Compra en Comercial de prueba $23.180","detectada",23180);
  expect("Comercial de prueba\nCLP 23,180 con débito","detectada",23180);
  expect("Compra en Ferretería de prueba $7.960","detectada",7960);
  expect("Ferretería de prueba\nCLP 7,960 con crédito","detectada",7960);
  expect("Compra en Farmacia de prueba $4.990","detectada",4990);
  expect("Farmacia de prueba\nCLP 4,990 con débito","detectada",4990);
  expect("Compra CLP $1.234.567,00","detectada",1234567);
  expect("Compra CLP 1,234,567","detectada",1234567);
  expect("Compra CLP 4,99","sin_monto",0);
  long sum=0;
  int count=0;
  long[] amounts={23180,7960,4990};
  String[] merchants={"Comercial de prueba","Ferretería de prueba","Farmacia de prueba"};
  for(int i=0;i<amounts.length;i++){
   long amount=amounts[i];
   String merchant=merchants[i];
   FinanceNoticeParser.Result bank=FinanceNoticeParser.parse(
       "Compra en "+merchant+" $"+String.format(java.util.Locale.GERMANY,"%,d",amount),"Banco Falabella");
   FinanceNoticeParser.Result wallet=FinanceNoticeParser.parse(
       merchant+"\nCLP "+String.format(java.util.Locale.US,"%,d",amount)+" con débito","Google Wallet");
   if(!bank.reason.equals("detectada")||!wallet.reason.equals("detectada"))throw new AssertionError("Aviso rechazado");
   if(!FinanceNoticeParser.samePurchase("Banco Falabella","Google Wallet",bank.amount,wallet.amount,
       bank.type,wallet.type,bank.transfer,wallet.transfer,30000,"","",merchant,merchant))
    throw new AssertionError("Par Banco/Wallet no reconocido");
   sum+=bank.amount;
   count++;
  }
  if(count!=3||sum!=36130)throw new AssertionError("Total incorrecto: "+count+" / "+sum);
  System.out.println("FinanceNoticeParser: montos y coincidencias Banco/Wallet verificados");
 }
}
