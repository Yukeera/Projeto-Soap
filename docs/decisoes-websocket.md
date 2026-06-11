# Planning Poker — Decisões técnicas da camada WebSocket

Documento de apoio à entrega da atividade de WebSocket. Sintetiza as
decisões obrigatórias pedidas pelo enunciado e responde as quatro questões
descritivas exigidas no PDF de evidências (máx. 5 linhas por item).

---

## 1. Decisões técnicas adotadas

| Decisão | Resposta resumida | Onde no código |
|---|---|---|
| Identificação do cliente | `Session.getId()` (UUID gerado pelo Tyrus) + `idJogador` UUID do domínio, atribuído no comando `entrar` | `PlanningPokerEndpoint.tratarEntrar()` |
| Armazenamento das conexões | `ConcurrentHashMap<idSala, CopyOnWriteArraySet<Session>>` no singleton `SessionRegistry`; metadados na própria `Session.getUserProperties()` | `SessionRegistry.java` |
| Tratamento de desconexão | `@OnClose` remove a sessão do registry, remove o jogador da sala via `PlanningPokerCore`, e dispara broadcast `jogadorSaiu` aos demais | `PlanningPokerEndpoint.onClose()` |
| Formato de mensagem | JSON (Jackson) — envelope `{ tipo, payload }` em ambas as direções | `app.js` e `PlanningPokerEndpoint` |

---

## 2. Respostas para o PDF de evidências

### a) Como as conexões dos clientes foram armazenadas?

As conexões ficam num `ConcurrentHashMap<String, CopyOnWriteArraySet<Session>>` indexado pelo
`idSala`, dentro do singleton `SessionRegistry`. Cada `Session` carrega seus metadados de
domínio (`idJogador`, `nome`, papel de moderador) na própria `Session.getUserProperties()`
da API Jakarta WebSocket — assim evitamos um segundo mapa reverso. As estruturas
concorrentes garantem broadcast seguro sob múltiplas threads sem locks externos.

### b) Como o sistema identifica um cliente conectado?

Em dois níveis. No transporte, o `Session.getId()` (UUID gerado pelo Tyrus) identifica
unicamente a conexão TCP/WebSocket. Na aplicação, o `idJogador` (UUID criado pelo serviço
quando o cliente envia o comando `entrar`) identifica o jogador no domínio — permitindo
distinguir jogadores mesmo se reconectarem no futuro. Ambos ficam acoplados à sessão
via `getUserProperties()`, junto com `idSala` e `nome`.

### c) O que aconteceria se a mesma funcionalidade fosse implementada usando polling?

Cada cliente teria que disparar um `GET /estadoDaSala` a cada N segundos. Com 5 jogadores
e poll de 2s, seriam ~150 requisições/minuto na sala, a maioria devolvendo "nada mudou".
A latência mínima percebida pelo time seria igual ao intervalo de polling — votos só
apareceriam após o próximo tick. Além disso, cada requisição reabre TCP/TLS, paga
handshake e transmite headers HTTP redundantes — desperdício de banda e CPU.

### d) Em quais cenários o WebSocket é mais adequado que uma API REST tradicional?

Quando o servidor precisa **empurrar** eventos sem ser perguntado (notificações,
chat, colaboração ao vivo, monitoramento), quando **latência baixa** importa (jogos,
trading, telemetria), quando há **muitas atualizações pequenas** entre cliente e
servidor (canal dedicado economiza handshake e headers), ou quando **múltiplos
clientes** precisam reagir simultaneamente ao mesmo evento (broadcast nativo).
REST continua melhor para CRUD transacional, operações idempotentes e cacheáveis.

---

## 3. Sobre a coexistência SOAP + WebSocket

O servidor mantém o **mesmo estado em memória** (`PlanningPokerCore`) acessado pelas
duas camadas. A camada SOAP continua existindo para validações transacionais e
auditoria do contrato formal (WSDL). A camada WebSocket cobre o que SOAP não
resolve bem: distribuir eventos em tempo real para todos os interessados sem precisar
que cada cliente fique consultando. Cada camada faz o que sabe fazer melhor.
