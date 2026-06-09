"""
Demonstracao automatica do cliente Planning Poker SOAP.

Roteiro: cria uma sala, faz 3 jogadores entrarem, inicia uma rodada,
todos votam, modera revela. No final dispara uma chamada invalida
para mostrar o tratamento de SOAPFault.
"""

from zeep import Client
from zeep.exceptions import Fault

WSDL_URL = "http://localhost:8080/planningpoker?wsdl"


def linha(titulo: str) -> None:
    print()
    print("=" * 60)
    print(f"  {titulo}")
    print("=" * 60)


def main() -> None:
    linha("Conectando ao servico SOAP")
    print(f"  WSDL: {WSDL_URL}")
    client = Client(WSDL_URL)
    svc = client.service
    print("  Conectado. Operacoes disponiveis:")
    for op in client.wsdl.services["PlanningPokerService"].ports["PlanningPokerPort"].binding._operations:
        print(f"   - {op}")

    linha("1) Moderador cria a sala")
    resp = svc.criarSala(nomeModerador="Alice (PO)")
    id_sala = resp.idSala
    id_moderador = resp.idModerador
    print(f"  idSala     = {id_sala}")
    print(f"  idModerador= {id_moderador}")

    linha("2) Outros jogadores entram na sala")
    id_bob = svc.entrarSala(idSala=id_sala, nomeJogador="Bob (Dev)")
    id_carol = svc.entrarSala(idSala=id_sala, nomeJogador="Carol (Dev)")
    print(f"  Bob   -> idJogador={id_bob}")
    print(f"  Carol -> idJogador={id_carol}")

    linha("3) Moderadora inicia rodada de estimativa")
    tarefa = "Implementar tela de login com OAuth"
    id_rodada = svc.iniciarRodada(
        idSala=id_sala,
        idModerador=id_moderador,
        descricaoTarefa=tarefa,
    )
    print(f"  Tarefa  : {tarefa}")
    print(f"  idRodada: {id_rodada}")

    linha("4) Cada jogador vota em segredo")
    print(svc.votar(idRodada=id_rodada, idJogador=id_moderador, carta="5"))
    print(svc.votar(idRodada=id_rodada, idJogador=id_bob, carta="3"))
    print(svc.votar(idRodada=id_rodada, idJogador=id_carol, carta="13"))

    linha("5) Consultando estado (votos contados, valores ocultos)")
    estado = svc.consultarEstadoRodada(idRodada=id_rodada)
    print(f"  Tarefa     : {estado.descricaoTarefa}")
    print(f"  Jogadores  : {estado.totalJogadores}")
    print(f"  Votos      : {estado.totalVotos}")
    print(f"  Revelada?  : {estado.revelada}")

    linha("6) Moderadora REVELA a rodada")
    votos = svc.revelarRodada(idRodada=id_rodada, idModerador=id_moderador)
    for v in votos:
        print(f"  {v.nomeJogador:20s} -> carta {v.carta}")
    print("\n  >> Divergencia detectada (3 vs 13): time deveria discutir e revotar.")

    linha("7) DEMO de erro: jogador comum tenta revelar rodada")
    try:
        svc.revelarRodada(idRodada=id_rodada, idModerador=id_bob)
    except Fault as f:
        print(f"  SOAPFault capturado!")
        print(f"  Mensagem: {f.message}")
        detail = f.detail
        if detail is not None:
            print(f"  Detail XML:\n{detail.text if hasattr(detail, 'text') else detail}")

    linha("8) DEMO de erro: voto com carta invalida")
    try:
        id_rodada2 = svc.iniciarRodada(
            idSala=id_sala, idModerador=id_moderador,
            descricaoTarefa="Tarefa de teste",
        )
        svc.votar(idRodada=id_rodada2, idJogador=id_bob, carta="99")
    except Fault as f:
        print(f"  SOAPFault capturado: {f.message}")

    linha("Demo concluida com sucesso")


if __name__ == "__main__":
    main()
