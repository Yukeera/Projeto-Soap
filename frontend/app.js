/* =============================================================
   Planning Poker - Frontend (HTML + JS puro)
   ============================================================= */

const WS_URL = `ws://${location.hostname}:8081/planningpoker`;
const CARTAS = ["1", "2", "3", "5", "8", "13", "21", "?", "cafe"];

// ----------------------------- estado local --------------------
const state = {
    ws: null,
    idSala: null,
    idJogador: null,
    nome: null,
    souModerador: false,
    rodadaAtual: null,        // { idRodada, descricao, revelada }
    jogadores: [],            // [{ nome, moderador, votou }]
    minhaCarta: null,
};

// ----------------------------- elementos -----------------------
const $ = id => document.getElementById(id);

// ============================================================
// CONEXÃO WEBSOCKET
// ============================================================
function conectar() {
    setConnStatus("conectando...", "off");
    state.ws = new WebSocket(WS_URL);

    state.ws.onopen = () => {
        setConnStatus("conectado", "on");
    };

    state.ws.onmessage = (evt) => {
        let msg;
        try { msg = JSON.parse(evt.data); }
        catch (e) { console.error("JSON invalido:", evt.data); return; }
        despachar(msg);
    };

    state.ws.onclose = () => {
        setConnStatus("desconectado", "off");
    };

    state.ws.onerror = (e) => {
        setConnStatus("erro de conexao", "error");
        console.error(e);
    };
}

function send(tipo, payload = {}) {
    if (!state.ws || state.ws.readyState !== WebSocket.OPEN) {
        toast("Não conectado ao servidor");
        return;
    }
    state.ws.send(JSON.stringify({ tipo, payload }));
}

function setConnStatus(texto, classe) {
    const dot = document.querySelector("#connStatus .dot");
    dot.className = "dot dot-" + classe;
    $("connStatusText").textContent = texto;
}

// ============================================================
// DISPATCH DE EVENTOS DO SERVIDOR
// ============================================================
function despachar(msg) {
    console.log("<<", msg);
    switch (msg.tipo) {
        case "voceEntrou":      onVoceEntrou(msg.payload); break;
        case "jogadorEntrou":   onJogadorEntrou(msg.payload); break;
        case "jogadorSaiu":     onJogadorSaiu(msg.payload); break;
        case "rodadaIniciada":  onRodadaIniciada(msg.payload); break;
        case "votoRegistrado":  onVotoRegistrado(msg.payload); break;
        case "rodadaRevelada":  onRodadaRevelada(msg.payload); break;
        case "erro":            toast(msg.payload.mensagem || "Erro"); break;
        default:                console.warn("evento desconhecido:", msg.tipo);
    }
}

function onVoceEntrou(p) {
    state.idSala       = p.idSala;
    state.idJogador    = p.idJogador;
    state.nome         = p.nome;
    state.souModerador = p.souModerador;
    state.jogadores    = p.jogadores || [];
    state.rodadaAtual  = p.rodadaAtual || null;
    state.minhaCarta   = null;

    $("roomCode").textContent = p.idSala;
    $("roomBadge").classList.remove("hidden");
    irPara("screenRoom");

    renderJogadores();
    if (state.rodadaAtual && !state.rodadaAtual.revelada) {
        irFase("phaseVoting");
        $("taskDescription").textContent = state.rodadaAtual.descricao;
        renderCards();
        atualizarProgresso();
    } else {
        irFase("phaseLobby");
    }
    aplicarVisibilidadeModerador();
    logEvento(`Você entrou como <strong>${p.nome}</strong>${p.souModerador ? " (moderador)" : ""}`);
}

function onJogadorEntrou(p) {
    state.jogadores = p.jogadores;
    renderJogadores();
    logEvento(`<strong>${escapeHtml(p.nome)}</strong> entrou na sala`);
}

function onJogadorSaiu(p) {
    state.jogadores = p.jogadores || [];
    renderJogadores();
    logEvento(`<strong>${escapeHtml(p.nome)}</strong> saiu da sala`);
}

function onRodadaIniciada(p) {
    state.rodadaAtual = { idRodada: p.idRodada, descricao: p.descricao, revelada: false };
    state.minhaCarta = null;
    state.jogadores.forEach(j => j.votou = false);
    renderJogadores();

    $("taskDescription").textContent = p.descricao;
    irFase("phaseVoting");
    renderCards();
    atualizarProgresso();
    logEvento(`Rodada iniciada: <strong>${escapeHtml(p.descricao)}</strong>`);
}

function onVotoRegistrado(p) {
    const j = state.jogadores.find(j => j.nome === p.nomeJogador);
    if (j) j.votou = true;
    renderJogadores();
    atualizarProgresso(p.totalVotos, p.totalJogadores);
    logEvento(`<strong>${escapeHtml(p.nomeJogador)}</strong> votou (${p.totalVotos}/${p.totalJogadores})`);
}

function onRodadaRevelada(p) {
    state.rodadaAtual.revelada = true;
    $("revealedTask").textContent = p.descricao;
    renderRevealCards(p.votos);
    irFase("phaseReveal");
    aplicarVisibilidadeModerador();
    logEvento(`Rodada revelada (${p.votos.length} votos)`);
}

// ============================================================
// RENDERIZAÇÃO
// ============================================================
function renderJogadores() {
    const ul = $("playerList");
    ul.innerHTML = "";
    state.jogadores.forEach(j => {
        const li = document.createElement("li");
        li.className = "player" + (j.nome === state.nome ? " me" : "");
        li.innerHTML = `
            <span class="avatar">${initial(j.nome)}</span>
            <span class="nome">${escapeHtml(j.nome)}</span>
            ${j.moderador ? '<span class="badge">mod</span>' : ''}
            ${state.rodadaAtual && !state.rodadaAtual.revelada
                ? (j.votou
                    ? '<span class="voted" title="votou">✓</span>'
                    : '<span class="pending" title="aguardando voto"></span>')
                : ''}
        `;
        ul.appendChild(li);
    });
}

function renderCards() {
    const grid = $("cardsGrid");
    grid.innerHTML = "";
    CARTAS.forEach(c => {
        const btn = document.createElement("button");
        btn.className = "poker-card" + (state.minhaCarta === c ? " selected" : "");
        if (c === "?" || c === "cafe") btn.classList.add("special");
        btn.textContent = c === "cafe" ? "☕" : c;
        btn.addEventListener("click", () => votar(c));
        grid.appendChild(btn);
    });
}

function renderRevealCards(votos) {
    const cont = $("revealCards");
    cont.innerHTML = "";
    votos.forEach(v => {
        const card = document.createElement("div");
        card.className = "reveal-card";
        const carta = v.carta === "cafe" ? "☕" : v.carta;
        card.innerHTML = `
            <span class="carta">${carta}</span>
            <span class="nome">${escapeHtml(v.nomeJogador)}</span>
        `;
        cont.appendChild(card);
    });
}

function atualizarProgresso(totalVotos, totalJogadores) {
    if (totalVotos === undefined) {
        totalVotos = state.jogadores.filter(j => j.votou).length;
        totalJogadores = state.jogadores.length;
    }
    $("voteProgressText").textContent = `${totalVotos} de ${totalJogadores} votaram`;
    const pct = totalJogadores > 0 ? (totalVotos / totalJogadores) * 100 : 0;
    $("voteProgressBar").style.width = pct + "%";
}

function irPara(idScreen) {
    document.querySelectorAll(".screen").forEach(s => s.classList.remove("active"));
    $(idScreen).classList.add("active");
}

function irFase(idFase) {
    document.querySelectorAll(".phase").forEach(p => p.classList.remove("active"));
    $(idFase).classList.add("active");
}

function aplicarVisibilidadeModerador() {
    if (state.souModerador) {
        $("moderatorTools").classList.remove("hidden");
        $("moderatorRevealZone").classList.remove("hidden");
        $("moderatorNewRoundZone").classList.remove("hidden");
        $("waitingNewRound").classList.add("hidden");
    } else {
        $("moderatorTools").classList.add("hidden");
        $("moderatorRevealZone").classList.add("hidden");
        $("moderatorNewRoundZone").classList.add("hidden");
        $("waitingNewRound").classList.remove("hidden");
    }
}

// ============================================================
// AÇÕES DO USUÁRIO
// ============================================================
function votar(carta) {
    state.minhaCarta = carta;
    renderCards();
    send("votar", { carta });
}

function iniciarRodada(descricao) {
    if (!descricao || !descricao.trim()) {
        toast("Descreva a tarefa antes de iniciar");
        return;
    }
    send("iniciarRodada", { descricao: descricao.trim() });
}

// ============================================================
// LISTENERS DE FORMULARIOS
// ============================================================
function inicializarFormularios() {
    $("tabCreate").addEventListener("click", () => switchTab("create"));
    $("tabJoin").addEventListener("click",   () => switchTab("join"));

    $("formCreate").addEventListener("submit", (e) => {
        e.preventDefault();
        const nome = $("nomeCreate").value.trim();
        if (!nome) return;
        send("entrar", { nome });
    });

    $("formJoin").addEventListener("submit", (e) => {
        e.preventDefault();
        const idSala = $("codigoSala").value.trim().toUpperCase();
        const nome   = $("nomeJoin").value.trim();
        if (!idSala || !nome) return;
        send("entrar", { nome, idSala });
    });

    $("btnIniciarRodada").addEventListener("click", () => {
        iniciarRodada($("descricaoTarefa").value);
        $("descricaoTarefa").value = "";
    });

    $("btnRevelar").addEventListener("click", () => send("revelar"));

    $("btnNovaRodada").addEventListener("click", () => {
        const d = $("proximaTarefa").value;
        if (!d || !d.trim()) { toast("Descreva a próxima tarefa"); return; }
        send("novaRodada", { descricao: d.trim() });
        $("proximaTarefa").value = "";
    });
}

function switchTab(tab) {
    $("tabCreate").classList.toggle("active", tab === "create");
    $("tabJoin").classList.toggle("active",   tab === "join");
    $("formCreate").classList.toggle("active", tab === "create");
    $("formJoin").classList.toggle("active",   tab === "join");
}

// ============================================================
// UTIL
// ============================================================
function logEvento(html) {
    const ul = $("eventLog");
    const li = document.createElement("li");
    const hora = new Date().toLocaleTimeString();
    li.innerHTML = `<span style="color:var(--text-mute);font-family:var(--font-mono);font-size:11px">${hora}</span> ${html}`;
    ul.appendChild(li);
    ul.scrollTop = ul.scrollHeight;
}

function toast(texto) {
    const t = $("toast");
    t.textContent = texto;
    t.classList.remove("hidden");
    clearTimeout(t._timer);
    t._timer = setTimeout(() => t.classList.add("hidden"), 4000);
}

function initial(nome) {
    return (nome || "?").trim().charAt(0).toUpperCase();
}

function escapeHtml(s) {
    return String(s || "")
        .replace(/&/g, "&amp;").replace(/</g, "&lt;")
        .replace(/>/g, "&gt;").replace(/"/g, "&quot;");
}

// ============================================================
// BOOT
// ============================================================
document.addEventListener("DOMContentLoaded", () => {
    inicializarFormularios();
    conectar();
});
