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
  System.out.println("FinanceNoticeParser: 15 checks passed");
 }
}
