# 💳 Maquininha Web — Sistema de Pagamento Online

Sistema web PHP para aceitar pagamentos com cartão de crédito/débito e PIX via Mercado Pago — interface de terminal de pagamento no navegador.

![Language](https://img.shields.io/badge/Stack-PHP%20%7C%20MySQL-purple) ![License](https://img.shields.io/badge/Licen%C3%A7a-MIT-blue)

---

## 🎯 O que faz

- Interface de terminal POS no navegador (mobile-first)
- Aceita cartão de crédito, débito e PIX via Mercado Pago
- Processamento de pagamento com status em tempo real
- Painel admin com histórico de transações
- Webhook para confirmação de pagamento
- API REST para integração com outros sistemas

### MoreFun MF360 (módulo Android separado)

A pasta **android-mf360/** contém um aplicativo complementar Android 10+.
Ele pode emitir Pix em BRL usando **as APIs PHP já existentes** (HTTPS), mostrar
QR e consultar o pagamento. Nunca coloca o Access Token Mercado Pago no terminal.

Para cartões por aproximação, chip ou tarja, o aplicativo identifica o modo
solicitado mas **não cobra** até obtermos SDK autorizado de adquirente
homologada para a MF360. O formulário de cartão digitado deste site continua
funcionando de forma independente. Veja **android-mf360/README.md**.


## ⚙️ Instalação

### 1. Banco de dados

```sql
-- Importe o arquivo sql/database.sql no MySQL/MariaDB
mysql -u root -p maquininha_web < sql/database.sql
```

### 2. Configuração

```bash
# Copie o .env.example
cp .env.example .env
# Preencha com suas credenciais
```

Configure DB_USER, DB_PASS, MP_ACCESS_TOKEN, MP_PUBLIC_KEY e ADMIN_SENHA_HASH
no ambiente do servidor PHP (Apache, PHP-FPM, Docker). O projeto nao carrega
arquivos .env automaticamente. Nao use usuario MySQL root.

ADMIN_SENHA_HASH deve ser gerado pelo PHP usando password_hash e senha
longa e unica. Nunca exponha a senha real no codigo ou em comandos/logs.
A aplicacao nao inicia sem as variaveis obrigatorias configuradas.


### Obter credenciais Mercado Pago

1. Acesse [developers.mercadopago.com](https://www.mercadopago.com.br/developers/pt/docs)
2. Crie um app em **Suas integrações**
3. Copie o `Access Token` e `Public Key`

## 📂 Estrutura

```
maquininha-web-php/
├── index.php          # Terminal de pagamento
├── admin/             # Painel administrativo
├── api/               # Endpoints REST
├── assets/            # CSS, JS, imagens
├── includes/          # Funções auxiliares
├── sql/               # Schema do banco
├── webhook_mp.php     # Webhook do Mercado Pago
└── config.php         # Configurações
```

## 🔒 Segurança

- Validação de webhook via assinatura HMAC
- Dados de cartão nunca passam pelo servidor (tokenização MP)
- Painel admin protegido por senha

## 📄 Licença

MIT

---
Feito com ☕ no Brasil 🇧🇷
