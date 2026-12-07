# 🎨 Módulo Frontend Mobile — Sportfy

**Responsáveis Técnicos**: Eduardo Sabio[cite: 5]  
**Tecnologias**: React Native / Flutter, Axios, Context API, Expo[cite: 3, 5]
# 🔒 Módulo Cibersegurança & Qualidade — Sportfy

**Responsável Técnico**: Fabiano[cite: 5]  
**Tecnologias**: OWASP ZAP, JWT, Bcrypt, LGPD Compliance, Helmet.js[cite: 3, 5]
# ⚙️ Módulo Backend & API REST — Sportfy

**Responsável Técnico**: Danilo[cite: 5]  
**Tecnologias**: Node.js / Python (FastAPI / Express), JWT, REST API, Docker[cite: 3, 5]

---

## 🎯 Objetivo do Módulo

Prover uma experiência de usuário (UX/UI) fluida, intuitiva e responsiva para o aplicativo mobile Sportfy, consumindo as APIs REST para gerenciamento de perfil e partidas esportivas[cite: 3, 5].

---

## 📱 Telas Implementadas

* **Home / Splash Screen**: Apresentação inicial da marca e atalhos rápidos[cite: 3, 5].
* **Login & Criar Conta**: Formulários interativos para autenticação e cadastro de novos atletas[cite: 3, 5].
* **Ver Eventos**: Feed em cards exibindo fotos, locais, modalidades e número de participantes[cite: 3, 5].
* **Criar Evento**: Formulário completo para criação de partidas com upload de imagem e escolha de esporte[cite: 3, 5].
* **Conta / Perfil**: Exibição da avaliação (estrelas), biografia, localização e esportes favoritos do usuário[cite: 3, 5].

---

## 🛠️ Como Executar Este Módulo Localmente

```bash
# 1. Acesse o diretório do frontend
cd frontend
Assegurar a proteção dos dados sensíveis dos usuários, garantir a autenticação segura no app e realizar a análise contínua de vulnerabilidades para aplicação do conceito *Security by Design*[cite: 3, 5].

---

## 🛡️ Diretrizes e Implementações de Segurança

* **Criptografia de Senhas**: Utilização do algoritmo `bcrypt` com salt para armazenamento seguro de credenciais no banco de dados[cite: 3, 5].
* **Autenticação Stateless**: Emissão de Tokens `JWT` com tempo de expiração curto para validação de rotas protegidas[cite: 3, 5].
* **Proteção contra OWASP Top 10**: Prevenção contra SQL Injection, XSS e sanitização rigorosa de entradas de formulário na API[cite: 3, 5].
* **Conformidade LGPD**: Tratamento adequado e transparente dos dados cadastrais e de localização dos usuários[cite: 3].
* **Análise de Vulnerabilidades**: Execução de testes de estresse, varredura de falhas e conteinerização isolada com Docker[cite: 3, 5].
Servir como a camada central de inteligência e regra de negócio do Sportfy, disponibilizando endpoints seguros para que a aplicação mobile possa cadastrar usuários, autenticar sessões, criar e listar partidas esportivas[cite: 3, 5].

---

## 🚀 Endpoints Principais

### 🔑 Autenticação e Usuários
* **`POST /api/auth/register`**: Cadastro de novos usuários[cite: 5].
* **`POST /api/auth/login`**: Autenticação e geração de Token JWT[cite: 3, 5].
* **`GET /api/users/profile`**: Consulta e edição de dados do perfil (bio, localização e esportes favoritos)[cite: 3, 5].

### ⚽ Gerenciamento de Eventos
* **`GET /api/events`**: Listagem e filtragem de eventos esportivos na região[cite: 3, 5].
* **`POST /api/events`**: Criação de novo evento esportivo (upload de imagem, data, local e esporte)[cite: 3, 5].
* **`GET /api/events/:id`**: Detalhes de um evento específico e lista de participantes confirmados[cite: 3, 5].

---

## 🛠️ Como Executar Este Módulo Localmente

```bash
# 1. Acesse o diretório do backend
cd backend

# 2. Instale as dependências
npm install

# 3. Inicie o servidor do Expo / Metro Bundler
npx expo start
