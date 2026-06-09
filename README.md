# Planning Poker — Web Service SOAP

Atividade acadêmica de **Sistemas Distribuídos** — implementação de um
micro-serviço SOAP completo, com servidor Java (Jakarta JAX-WS) e cliente
consumidor em Python (zeep), demonstrando interoperabilidade entre tecnologias
distintas.

## Tema

**Planning Poker** é uma técnica usada por times ágeis para estimar o esforço
de tarefas. Cada participante escolhe uma carta (sequência de Fibonacci:
`1, 2, 3, 5, 8, 13, 21, ?, cafe`) em segredo e todos revelam ao mesmo tempo —
evitando que o palpite de um influencie o do outro.

O serviço foi desenhado com a **futura evolução em mente**: o estado
compartilhado (salas, rodadas, votos) ficará no servidor, e numa segunda fase
o projeto receberá um canal **WebSocket** complementar para fazer *broadcast*
de eventos em tempo real (entrada de jogador, voto registrado, revelação
simultânea). O SOAP continua sendo a camada de **comandos com validação
formal**, enquanto o WebSocket assumirá a camada de **notificação em tempo
real**.

## Arquitetura

```
+------------------+   SOAP/HTTP (XML)   +------------------+
|  Cliente Python  | <-----------------> |  Servidor Java   |
|     (zeep)       |                     |   (JAX-WS RI)    |
+------------------+   WSDL: ?wsdl       +------------------+
                                                |
                                                v
                                         Estado em memoria
                                         (ConcurrentHashMap)
```

- **Servidor**: Java 21+, Jakarta XML Web Services 4.0.x, Eclipse Metro RI,
  `Endpoint.publish()` no HTTP server embutido (sem Tomcat/Spring).
- **Cliente**: Python 3.x + biblioteca `zeep` (consome o WSDL e gera o proxy
  dinâmicamente em runtime).
- **Endpoint**: `http://localhost:8080/planningpoker`
- **WSDL**: `http://localhost:8080/planningpoker?wsdl`
- **XSD**:  `http://localhost:8080/planningpoker?xsd=1`

## Operações expostas

| Operação | Quem usa | Descrição |
|---|---|---|
| `criarSala` | Moderador | Cria uma sala nova e devolve `idSala` + `idModerador` |
| `entrarSala` | Jogadores | Entra em sala existente, devolve `idJogador` |
| `iniciarRodada` | Moderador | Inicia uma rodada para estimar uma tarefa |
| `votar` | Jogadores | Registra um voto privadamente |
| `consultarEstadoRodada` | Qualquer um | Mostra quantos votaram (sem revelar valores) |
| `revelarRodada` | Moderador | Revela todos os votos simultaneamente |

### SOAPFaults definidos

Todos os erros de domínio retornam um `PlanningPokerFault` contendo
`codigo` e `mensagem`:

- `NOME_INVALIDO`, `SALA_NAO_ENCONTRADA`, `NAO_EH_MODERADOR`,
  `TAREFA_INVALIDA`, `RODADA_NAO_ENCONTRADA`, `RODADA_JA_REVELADA`,
  `JOGADOR_INVALIDO`, `CARTA_INVALIDA`, `VOTACAO_INCOMPLETA`.

## Como executar

### 1. Pré-requisitos

- **JDK 21+** (testado em OpenJDK 25)
- **Maven 3.9+** (incluso em `tools/apache-maven-3.9.9/` para Windows)
- **Python 3.10+**

### 2. Subir o servidor SOAP

```bash
cd servidor-java
..\tools\apache-maven-3.9.9\bin\mvn.cmd clean package
java -jar target/planning-poker-server.jar
```

Saída esperada:

```
=====================================================
  Planning Poker SOAP Service
=====================================================
  Endpoint publicado em: http://localhost:8080/planningpoker
  WSDL disponivel em:    http://localhost:8080/planningpoker?wsdl
=====================================================
```

### 3. Rodar o cliente Python

Em outro terminal:

```bash
cd cliente-python
pip install -r requirements.txt
python demo.py        # roteiro automatico (recomendado para apresentacao)
# ou
python cliente.py     # menu interativo (varias instancias = varios jogadores)
```

### 4. Testar com SoapUI

1. Abra o SoapUI e crie um **New SOAP Project**.
2. Aponte o WSDL para `http://localhost:8080/planningpoker?wsdl` (servidor
   precisa estar no ar).
3. O SoapUI gera automaticamente requisições de exemplo para as 6 operações.
4. Para **exportar a documentação**: `File → Export → Generate Project
   Report` (ou use a opção *Generate WSDL/Project Documentation*).
5. Salvar o projeto em `soapui/`.

#### Casos de teste sugeridos

| Cenário | Operação | Resultado esperado |
|---|---|---|
| **Caminho feliz** | criarSala → entrarSala → iniciarRodada → votar(x3) → revelarRodada | Lista de votos |
| **Sala inexistente** | entrarSala(idSala="XXXXXX") | SOAPFault `SALA_NAO_ENCONTRADA` |
| **Não é moderador** | revelarRodada com idJogador comum | SOAPFault `NAO_EH_MODERADOR` |
| **Carta inválida** | votar(carta="99") | SOAPFault `CARTA_INVALIDA` |
| **Rodada já revelada** | votar após revelarRodada | SOAPFault `RODADA_JA_REVELADA` |

## Estrutura do projeto

```
Projeto-Soap/
├── servidor-java/                        Servidor SOAP (Maven)
│   ├── pom.xml
│   └── src/main/java/com/planningpoker/
│       ├── Publisher.java                Bootstrap (Endpoint.publish)
│       ├── PlanningPokerService.java     SEI (interface do servico)
│       ├── PlanningPokerServiceImpl.java SIB (implementacao)
│       ├── RespostaCriarSala.java        DTO da resposta de criarSala
│       ├── EstadoRodada.java             DTO de estado da rodada
│       ├── modelo/                       Sala, Rodada, Jogador, Voto, CartaPoker
│       └── excecao/                      PlanningPokerFault + FaultInfo
├── cliente-python/                       Cliente consumidor (zeep)
│   ├── requirements.txt
│   ├── demo.py                           Roteiro automatico (demo)
│   └── cliente.py                        Menu interativo (multi-jogador)
├── docs/
│   ├── PlanningPokerService.wsdl         WSDL gerado e salvo
│   └── PlanningPokerService.xsd          XSD gerado e salvo
├── soapui/                               Casos de teste SoapUI (a popular)
├── tools/apache-maven-3.9.9/             Maven local (Windows)
└── README.md
```

## Justificativa técnica (resumida)

**Por que SOAP foi adequado a este cenário:**

O Planning Poker exige que cada chamada respeite regras estritas (apenas o
moderador inicia/revela; cartas precisam ser da escala fixa; rodada revelada
não aceita mais votos). O **contrato formal via WSDL + tipagem rígida do XML
Schema** garante essas regras já na assinatura do serviço — o cliente Python,
em uma linguagem totalmente diferente, validou e consumiu o contrato sem que
fosse necessário documentação adicional. Os `SOAPFault` carregam código e
mensagem estruturados, o que diferencia erros de domínio dos erros de
transporte, algo mais difícil de padronizar em REST/JSON ad-hoc. Por fim, a
fase futura com WebSocket faz sentido conjunto: SOAP é ideal para as
*transações* (votos auditáveis), WebSocket vai cobrir o *broadcast* de eventos.

**Dificuldade técnica enfrentada:**

O material da aula usa as anotações `javax.jws.WebService` / `javax.xml.ws`,
mas o JDK moderno (Java 11+) **removeu o JAX-WS do runtime**. Foi preciso
adotar a continuação do projeto na Eclipse Foundation — **Jakarta XML Web
Services 4.x** (`jakarta.jws.*` / `jakarta.xml.ws.*`) + **Eclipse Metro
4.0.3** como implementação de referência, declaradas como dependências Maven.
Funcionalmente é o mesmo modelo SEI/SIB do PDF, mas o pacote mudou
(`javax` → `jakarta`).
