"""
Cliente interativo do Planning Poker SOAP.

Usa zeep para consumir o WSDL publicado pelo servidor Java.
Voce pode rodar varias instancias deste script em terminais diferentes
para simular varios jogadores na mesma sala.
"""

from zeep import Client
from zeep.exceptions import Fault

WSDL_URL = "http://localhost:8080/planningpoker?wsdl"

CARTAS_VALIDAS = ["1", "2", "3", "5", "8", "13", "21", "?", "cafe"]


def conectar():
    print(f"Conectando em {WSDL_URL} ...")
    return Client(WSDL_URL).service


def menu_principal() -> str:
    print()
    print("--- Planning Poker (cliente Python) ---")
    print("  1) Criar nova sala (vira moderador)")
    print("  2) Entrar em sala existente")
    print("  3) Iniciar rodada (so moderador)")
    print("  4) Votar")
    print("  5) Consultar estado da rodada")
    print("  6) Revelar rodada (so moderador)")
    print("  0) Sair")
    return input("Opcao: ").strip()


def fluxo(svc) -> None:
    estado = {
        "id_sala": None,
        "id_jogador": None,
        "id_rodada": None,
        "sou_moderador": False,
    }

    while True:
        op = menu_principal()
        try:
            if op == "1":
                nome = input("Seu nome: ").strip()
                r = svc.criarSala(nomeModerador=nome)
                estado["id_sala"] = r.idSala
                estado["id_jogador"] = r.idModerador
                estado["sou_moderador"] = True
                print(f"[OK] Sala criada: {r.idSala}")
                print(f"     Compartilhe esse codigo com o time.")

            elif op == "2":
                id_sala = input("Codigo da sala: ").strip().upper()
                nome = input("Seu nome: ").strip()
                id_jog = svc.entrarSala(idSala=id_sala, nomeJogador=nome)
                estado["id_sala"] = id_sala
                estado["id_jogador"] = id_jog
                estado["sou_moderador"] = False
                print(f"[OK] Entrou na sala {id_sala}")

            elif op == "3":
                if not estado["sou_moderador"]:
                    print("[!] Apenas o moderador pode iniciar rodadas.")
                    continue
                tarefa = input("Descricao da tarefa: ").strip()
                id_rodada = svc.iniciarRodada(
                    idSala=estado["id_sala"],
                    idModerador=estado["id_jogador"],
                    descricaoTarefa=tarefa,
                )
                estado["id_rodada"] = id_rodada
                print(f"[OK] Rodada iniciada: {id_rodada}")
                print(f"     Avise os jogadores. Eles devem usar opcao 4.")

            elif op == "4":
                id_rodada = input(
                    f"idRodada [{estado['id_rodada'] or ''}]: "
                ).strip() or estado["id_rodada"]
                if not id_rodada:
                    print("[!] Informe o idRodada.")
                    continue
                print(f"Cartas validas: {', '.join(CARTAS_VALIDAS)}")
                carta = input("Sua carta: ").strip()
                msg = svc.votar(
                    idRodada=id_rodada,
                    idJogador=estado["id_jogador"],
                    carta=carta,
                )
                estado["id_rodada"] = id_rodada
                print(f"[OK] {msg}")

            elif op == "5":
                id_rodada = input(
                    f"idRodada [{estado['id_rodada'] or ''}]: "
                ).strip() or estado["id_rodada"]
                if not id_rodada:
                    print("[!] Informe o idRodada.")
                    continue
                e = svc.consultarEstadoRodada(idRodada=id_rodada)
                print(f"  Tarefa    : {e.descricaoTarefa}")
                print(f"  Jogadores : {e.totalJogadores}")
                print(f"  Votos     : {e.totalVotos}")
                print(f"  Revelada? : {e.revelada}")

            elif op == "6":
                if not estado["sou_moderador"]:
                    print("[!] Apenas o moderador pode revelar.")
                    continue
                id_rodada = input(
                    f"idRodada [{estado['id_rodada'] or ''}]: "
                ).strip() or estado["id_rodada"]
                votos = svc.revelarRodada(
                    idRodada=id_rodada,
                    idModerador=estado["id_jogador"],
                )
                print("=== RESULTADO ===")
                for v in votos:
                    print(f"  {v.nomeJogador:20s} -> {v.carta}")

            elif op == "0":
                print("Ate logo.")
                return
            else:
                print("[!] Opcao invalida.")

        except Fault as f:
            print(f"[SOAPFault] {f.message}")
        except Exception as ex:
            print(f"[Erro] {ex}")


def main() -> None:
    svc = conectar()
    fluxo(svc)


if __name__ == "__main__":
    main()
