package com.projeto.ui;

import java.io.EOFException;
import java.io.IOError;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.jline.keymap.BindingReader;
import org.jline.keymap.KeyMap;
import org.jline.reader.EndOfFileException;
import org.jline.terminal.Attributes;
import org.jline.terminal.Terminal;
import org.jline.terminal.TerminalBuilder;
import org.jline.utils.AttributedString;
import org.jline.utils.InfoCmp.Capability;

// AutoCloseable faz com que "try (ConsoleUI ui = new ConsoleUI())" na
// main rode o método close() e restaure o terminal quando termina.
public final class ConsoleUI implements AutoCloseable {

    private  static final int LARGURA_CAIXA = 80;

    private enum Acao {
        CIMA, BAIXO, CONFIRMAR, APAGAR, TEXTO, IGNORAR
    }

    private final Terminal terminal;
    private final Attributes atributosOriginais;
    private final BindingReader leitor;
    private final KeyMap<Acao> teclas;

    public ConsoleUI() throws IOException {
        this.terminal = TerminalBuilder.builder().system(true).encoding(StandardCharsets.UTF_8).build();

        this.leitor = new BindingReader(terminal.reader());
        this.teclas = configurarTeclas();

        // enterRawMode() faz o terminal funcionar que nem o Console.ReadKey() do C#, sem esperar enter ou
        // mostrar na tela a tecla. Ele retorna a configuração que o terminal tinha antes de carregar o modo.
        this.atributosOriginais = terminal.enterRawMode();

        // Abre a tela alternativa para que limparTela() possa limpar a área do programa
        // como o Console.Clear() do C#.
        terminal.puts(Capability.enter_ca_mode);
        terminal.flush();
    }

    public int exibirMenu(String titulo, String... opcoes) throws IOException {
        if (opcoes.length == 0) {
            throw new IllegalArgumentException("O menu deve possuir opções.");
        }
        int selecionado = 0;
        terminal.puts(Capability.cursor_invisible);
        try {
            desenharMenu(titulo, opcoes, selecionado);
            while (true) {
                Acao tecla = lerTecla();
                if (tecla == Acao.CONFIRMAR) {
                    return selecionado;
                }

                int anterior = selecionado;
                if (tecla == Acao.CIMA) {
                    selecionado = (selecionado == 0) ? opcoes.length - 1 : selecionado - 1;
                } else if (tecla == Acao.BAIXO) {
                    selecionado = (selecionado + 1) % opcoes.length;
                }
                // Teclas que não mudam a seleção deixam o menu como está.
                if (selecionado != anterior) {
                    desenharMenu(titulo, opcoes, selecionado);
                }
            }
        } finally {
            terminal.puts(Capability.cursor_normal);
            terminal.flush();
        }
    }

    private void desenharMenu(String titulo, String[] opcoes, int selecionado) {
        String[] linhas = new String[opcoes.length];
        for (int i = 0; i < opcoes.length; i++) {
            linhas[i] = (i == selecionado ? "❯ " : "  ") + opcoes[i];
        }
        desenharCaixa(titulo, linhas);
        escreverLinha("⇅ Selecionar | ↲ Confirmar");
        terminal.flush();
    }

    public void exibirMensagem(String titulo, String mensagem) throws IOException {
        // "\\R" divide o texto em qualquer tipo de quebra de linha (\n ou \r\n)
        desenharCaixa(titulo, mensagem.split("\\R", -1));
        aguardarEnter();
    }

    public void aguardarEnter() throws IOException {
        escreverLinha("Pressione ENTER para continuar…");
        terminal.flush();
        Acao tecla;
        do {
            tecla = lerTecla();
        } while (tecla != Acao.CONFIRMAR);
    }

    public String lerEntrada(String titulo, String mensagem) throws IOException {
        desenharCaixa(titulo, mensagem);

        // A primeira coluna é a borda, a segunda é o espaço antes da mensagem.
        int colunaInicial = larguraTexto(mensagem) + 2;
        int tamanhoMaximo = LARGURA_CAIXA - colunaInicial - 1;
        StringBuilder entrada = new StringBuilder();
        int larguraEntrada = 0;
        moverCursor(colunaInicial, 1);
        terminal.flush();
        while (true) {
            Acao tecla = lerTecla();
            if (tecla == Acao.CONFIRMAR) {
                return entrada.toString().trim();
            }

            if (tecla == Acao.APAGAR && !entrada.isEmpty()) {
                // Apaga o último caractere inteiro, inclusive se ele ocupa duas posições na String.
                int ultimoCaractere = entrada.offsetByCodePoints(entrada.length(), -1);
                entrada.setLength(ultimoCaractere);

                // Recua o cursor, sobrescreve com espaços e posiciona novamente.
                int novaLargura = larguraTexto(entrada.toString());
                int col = colunaInicial + novaLargura;
                moverCursor(col, 1);
                terminal.writer().print(" ".repeat(larguraEntrada - novaLargura));
                moverCursor(col, 1);
                terminal.flush();
                larguraEntrada = novaLargura;
            } else if (tecla == Acao.TEXTO) {
                // Aceita caracteres que da para imprimir, ignorando Tab, Ctrl e outros controles.
                String texto = leitor.getLastBinding();
                if (Character.isISOControl(texto.codePointAt(0))) {
                    continue;
                }
                int larguraTecla = larguraTexto(texto);
                if (larguraEntrada + larguraTecla <= tamanhoMaximo) {
                    entrada.append(texto);
                    larguraEntrada += larguraTecla;
                    terminal.writer().print(texto);
                    terminal.flush();
                }
            }
        }
    }

    public void exibirTabela(String titulo, String[] cabecalhos, List<String[]> linhas) throws IOException {
        if (cabecalhos.length == 0) {
            throw new IllegalArgumentException("A tabela deve possuir cabeçalhos.");
        }

        // Entre as bordas externas "│ … │", cada coluna soma 2 espaços de margem
        // e 1 separador "│". A última coluna não precisa desse separador.
        int margemInterna = cabecalhos.length * 3 - 1;

        // Calcula a largura mínima de cada coluna considerando cabeçalho e todas as células
        int[] larguras = new int[cabecalhos.length];
        for (int i = 0; i < cabecalhos.length; i++) {
            larguras[i] = Math.max(1, larguraTexto(cabecalhos[i]));
        }
        for (String[] linha : linhas) {
            for (int i = 0; i < Math.min(cabecalhos.length, linha.length); i++) {
                larguras[i] = Math.max(larguras[i], larguraTexto(linha[i]));
            }
        }

        int larguraInterna = margemInterna;
        for (int largura : larguras) {
            larguraInterna += largura;
        }
        // Se o título for maior que a tabela, estica a última coluna para manter as bordas alinhadas.
        int larguraTitulo = larguraTexto(titulo) + 4;
        if (larguraInterna < larguraTitulo) {
            larguras[larguras.length - 1] += larguraTitulo - larguraInterna;
            larguraInterna = larguraTitulo;
        }

        limparTela();
        desenharTopo(titulo, larguraInterna);
        escreverLinhaTabela(cabecalhos, larguras, true);
        escreverLinha(divisoria("├", "┼", "┤", larguras));

        for (String[] linha : linhas) {
            escreverLinhaTabela(linha, larguras, false);
        }

        escreverLinha(divisoria("╰", "┴", "╯", larguras));
        aguardarEnter();
    }

    private void escreverLinhaTabela(String[] linha, int[] larguras, boolean centralizar) {
        StringBuilder sb = new StringBuilder("│");
        for (int i = 0; i < larguras.length; i++) {
            String celula = i < linha.length ? linha[i] : "";
            String texto = centralizar ? centralizar(celula, larguras[i]) : ajustar(celula, larguras[i]);
            sb.append(" ").append(texto).append(" │");
        }
        escreverLinha(sb.toString());
    }

    private void desenharCaixa(String titulo, String... linhas) {
        limparTela();
        int larguraInterna = LARGURA_CAIXA - 2;
        desenharTopo(titulo, larguraInterna);
        for (String linha : linhas) {
            escreverLinha("│" + ajustar(" " + linha, larguraInterna) + "│");
        }
        escreverLinha("╰" + "─".repeat(larguraInterna) + "╯");
    }

    private void desenharTopo(String titulo, int larguraInterna) {
        String topo = "─ " + limitar(titulo, larguraInterna - 4) + " ";
        escreverLinha("╭" + topo + "─".repeat(larguraInterna - larguraTexto(topo)) + "╮");
    }

    private String divisoria(String esq, String meio, String dir, int[] larguras) {
        StringBuilder sb = new StringBuilder(esq);
        for (int i = 0; i < larguras.length; i++) {
            if (i > 0)
                sb.append(meio);
            sb.append("─".repeat(larguras[i] + 2));
        }
        return sb.append(dir).toString();
    }

    private static String ajustar(String texto, int largura) {
        String visivel = limitar(texto, largura);
        return visivel + " ".repeat(largura - larguraTexto(visivel));
    }

    private static String centralizar(String texto, int largura) {
        int espaco = largura - larguraTexto(texto);
        return " ".repeat(espaco / 2) + texto + " ".repeat(espaco - espaco / 2);
    }

    private static String limitar(String texto, int largura) {
        if (largura == 0) {
            return "";
        }
        AttributedString formatado = new AttributedString(texto);
        if (formatado.columnLength() > largura) {
            return formatado.columnSubSequence(0, largura - 1).toString() + "…";
        }
        return texto;
    }

    // Um caractere largo ocupa duas colunas. Um acento combinado pode não ocupar uma coluna extra.
    private static int larguraTexto(String texto) {
        return new AttributedString(texto).columnLength();
    }

    private void limparTela() {
        // Volta o cursor para o canto superior esquerdo e apaga até o fim da tela,
        // evitando empurrar telas anteriores para o histórico de rolagem.
        terminal.puts(Capability.cursor_home);
        terminal.puts(Capability.clr_eos);
    }

    private void moverCursor(int coluna, int linha) {
        // No JLine, cursor_address recebe primeiro a linha e depois a coluna (ambos começando em 0)
        terminal.puts(Capability.cursor_address, linha, coluna);
    }

    private void escreverLinha(String texto) {
        // Escreve sem flush. Quem desenha a tela envia tudo junto antes de ler a próxima tecla.
        terminal.writer().write(texto);
        terminal.writer().write(System.lineSeparator());
    }

    private KeyMap<Acao> configurarTeclas() {
        KeyMap<Acao> mapa = new KeyMap<>();
        mapa.setNomatch(Acao.TEXTO);
        mapa.setUnicode(Acao.TEXTO);
        // Espera 100 ms para o JLine distinguir um ESC sozinho do começo de uma sequência.
        mapa.setAmbiguousTimeout(100);

        for (Capability capacidade : Capability.values()) {
            if (capacidade.name().startsWith("key_")) {
                mapa.bind(Acao.IGNORAR, KeyMap.key(terminal, capacidade));
            }
        }

        // O JLine reconhece a sequência inteira de uma tecla especial. Assim, apertar
        // uma seta durante a digitação não insere os caracteres "[A" no texto.
        mapa.bind(Acao.IGNORAR, KeyMap.esc());
        // Setas enviam uma sequência de 3 caracteres iniciada por ESC. Dependendo do
        // modo do terminal, cima e baixo podem chegar como ESC [ A / ESC [ B ou ESC O A / ESC O B.
        mapa.bind(Acao.CIMA, KeyMap.key(terminal, Capability.key_up), "\033[A", "\033OA");
        mapa.bind(Acao.BAIXO, KeyMap.key(terminal, Capability.key_down), "\033[B", "\033OB");
        mapa.bind(Acao.CONFIRMAR, KeyMap.key(terminal, Capability.key_enter), "\r", "\n");
        // Backspace pode chegar como '\b' ou DEL ('\u007F') dependendo do terminal.
        mapa.bind(Acao.APAGAR, KeyMap.key(terminal, Capability.key_backspace), "\b", KeyMap.del());
        return mapa;
    }

    private Acao lerTecla() throws IOException {
        Acao acao;
        try {
            acao = leitor.readBinding(teclas);
        } catch (EndOfFileException e) {
            acao = null;
        } catch (IOError e) {
            throw new IOException(e.getCause());
        }
        // Quando a entrada acaba, não há mais teclas para esperar.
        if (acao == null) {
            throw new EOFException("Fim da entrada do terminal.");
        }
        return acao;
    }

    @Override
    public void close() throws IOException {
        terminal.puts(Capability.cursor_normal);
        terminal.puts(Capability.exit_ca_mode);
        terminal.flush();
        terminal.setAttributes(atributosOriginais);
        terminal.close();
    }
}
