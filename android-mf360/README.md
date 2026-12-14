# Integração Android MoreFun MF360 para Maquininha Web PHP

Este projeto é o **aplicativo complementar nativo**, separado do PHP e do pdv-local.
A aplicação PHP existente continua com Pix via QR Code e cartão digitado por tokenização
do Mercado Pago, sem alterações nesses fluxos.

## O que já funciona neste código

- Interface nativa Android para informar valor, escolher moeda BRL/PYG e modalidade
  Pix, aproximação, chip ou tarja.
- Diagnóstico local de fabricante/modelo, versão Android e disponibilidade do NFC
  público (NfcAdapter).
- Validação de valores e referências; interface PaymentEngine.CertifiedProcessor
  isolando o fornecedor de pagamentos.
- Para Pix em BRL, o app nativo usa HTTPS para chamar as APIs existentes
  api/criar_pix.php e api/status.php, mostra QR/copia e cola e consulta a
  aprovação pelo backend. Requer URL HTTPS com Mercado Pago funcionando.
- Sem fornecedor homologado configurado, as tentativas de **cartão físico**
  retornam **UNAVAILABLE**. Nunca simula aprovação de cartão.
- Testes de lógica Java sem dispositivo ou credenciais.

## O que depende de terceiros

1. Um adquirente/processador que **homologue o terminal MoreFun MF360 exato**,
   forneça SDK Android e autorize pagamentos presenciais.
2. SDK/serviço YSDK para acesso ao leitor integrado, com documentação e
   licença de uso apropriadas à versão do equipamento.
3. Configuração EMV, chaves em ambiente seguro, certificação/testes da adquirente
   e comunicação com o host autorizador. O app nunca recebe PIN, PAN, CVV ou trilhas.
4. Credenciais reais do servidor PHP para Pix (configuração atual do projeto web)
   e implantação HTTPS do site. Token MP fica exclusivamente no servidor.

**Mercado Pago Point API não transforma automaticamente um MF360 de outro
fornecedor em terminal Point.** A integração Point controla terminais Point
associados à conta correspondente.

## Compilação

- Android Studio + Android SDK 35 + JDK 17; Gradle 8.7/Android Gradle Plugin 8.6.1.
- Abra apenas esta pasta (android-mf360) no Android Studio.
- Gere pagamentos:assembleDebug; instale somente em aparelho cuja instalação
  de aplicativos de terceiros seja permitida.
- Para testar as regras sem Android, a partir desta pasta:

    javac -d build/verify core/src/main/java/br/bzk/mf360/core/PaymentEngine.java core/src/test/java/br/bzk/mf360/core/VerifyPaymentEngine.java
    java -cp build/verify br.bzk.mf360.core.VerifyPaymentEngine

## Integração do SDK autorizado

Implemente CertifiedProcessor em módulo Android dependente do SDK oficial.
Ele é o único componente que pode retornar APPROVED, sempre acompanhado da
referência verificável do adquirente. Não use leitura APDU/EMV própria para
substituir o fluxo certificado. Não publique chaves, logs de cartão ou dados
confidenciais no repositório.

Referências:

- [MoreFun YDemo/YSDK](https://github.com/mf-android/YDemo)
- [Documentação NFC Android](https://developer.android.com/reference/android/nfc/NfcAdapter)
- [Mercado Pago Point](https://www.mercadopago.com.br/developers/pt/docs/mp-point/overview)
