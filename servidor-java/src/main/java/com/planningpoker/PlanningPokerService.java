package com.planningpoker;

import com.planningpoker.excecao.PlanningPokerFault;
import com.planningpoker.modelo.Voto;
import jakarta.jws.WebMethod;
import jakarta.jws.WebParam;
import jakarta.jws.WebResult;
import jakarta.jws.WebService;
import jakarta.jws.soap.SOAPBinding;

import java.util.List;

@WebService(
        targetNamespace = "http://planningpoker.com/",
        name = "PlanningPokerService"
)
@SOAPBinding(style = SOAPBinding.Style.DOCUMENT, use = SOAPBinding.Use.LITERAL)
public interface PlanningPokerService {

    @WebMethod(operationName = "criarSala")
    @WebResult(name = "respostaCriarSala")
    RespostaCriarSala criarSala(
            @WebParam(name = "nomeModerador") String nomeModerador
    ) throws PlanningPokerFault;

    @WebMethod(operationName = "entrarSala")
    @WebResult(name = "idJogador")
    String entrarSala(
            @WebParam(name = "idSala") String idSala,
            @WebParam(name = "nomeJogador") String nomeJogador
    ) throws PlanningPokerFault;

    @WebMethod(operationName = "iniciarRodada")
    @WebResult(name = "idRodada")
    String iniciarRodada(
            @WebParam(name = "idSala") String idSala,
            @WebParam(name = "idModerador") String idModerador,
            @WebParam(name = "descricaoTarefa") String descricaoTarefa
    ) throws PlanningPokerFault;

    @WebMethod(operationName = "votar")
    @WebResult(name = "confirmacao")
    String votar(
            @WebParam(name = "idRodada") String idRodada,
            @WebParam(name = "idJogador") String idJogador,
            @WebParam(name = "carta") String carta
    ) throws PlanningPokerFault;

    @WebMethod(operationName = "revelarRodada")
    @WebResult(name = "votos")
    List<Voto> revelarRodada(
            @WebParam(name = "idRodada") String idRodada,
            @WebParam(name = "idModerador") String idModerador
    ) throws PlanningPokerFault;

    @WebMethod(operationName = "consultarEstadoRodada")
    @WebResult(name = "estado")
    EstadoRodada consultarEstadoRodada(
            @WebParam(name = "idRodada") String idRodada
    ) throws PlanningPokerFault;
}
