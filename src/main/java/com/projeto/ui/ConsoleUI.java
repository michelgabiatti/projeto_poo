package com.projeto.ui;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.jline.terminal.Attributes;
import org.jline.terminal.Terminal;
import org.jline.terminal.TerminalBuilder;
import org.jline.utils.InfoCmp.Capability;
import org.jline.utils.NonBlockingReader;

// AutoCloseable faz com que "try (ConsoleUI ui = new ConsoleUI())" na 
// main rode o método close() e restaure o terminal quando termina.
public class ConsoleUI implements AutoCloseable {

    public static final int LARGURA_CAIXA = 80;
    private static final char TECLA_ESC = '\u001B';
    private static final char TECLA_BACKSPACE = '\b';
    private static final char TECLA_DEL = '\u007F';

    private final Terminal terminal;
    private final Attributes atributosOriginais;
    private final NonBlockingReader leitor;

    public ConsoleUI() throws IOException {
        this.terminal = TerminalBuilder.builder().system(true).encoding(StandardCharsets.UTF_8).build();

        // enterRawMode() faz o terminal funcionar que nem o Console.ReadKey() do C#, sem esperar enter ou
        // mostrar na tela a tecla. Ele retorna a configuração que o terminal tinha antes de carregar o modo.
        this.atributosOriginais = terminal.enterRawMode();
        this.leitor = terminal.reader();

        // Abre a tela alternativa (sem histórico de rolagem); ao sair, o close() restaura a tela anterior
        terminal.puts(Capability.enter_ca_mode);
        terminal.flush();
    }

    public int exibirMenu(String titulo, String... opcoes) {
        if (opcoes.length == 0) {
            throw new IllegalArgumentException("O menu deve possuir opções.");
        }
        int selecionado = 0;
        terminal.puts(Capability.cursor_invisible);
        try {
            while (true) {
                String[] linhas = new String[opcoes.length];
                for (int i = 0; i < opcoes.length; i++) {
                    linhas[i] = (i == selecionado ? "❯ " : "  ") + opcoes[i];
                }
                desenharCaixa(titulo, linhas);
                escreverLinha("⇅ Selecionar | ↲ Confirmar");

                int ch = lerTecla();
                if (ch == '\r' || ch == '\n') {
                    return selecionado;
                }
                // Setas enviam uma sequência de 3 caracteres iniciada por ESC:
                // Linux/macOS: ESC [ A (cima) / ESC [ B (baixo)
                // Windows: ESC O A (cima) / ESC O B (baixo)
                if (ch == TECLA_ESC && temMaisTeclas()) {
                    int tipo = lerTecla();
                    if ((tipo == '[' || tipo == 'O') && temMaisTeclas()) {
                        int direcao = lerTecla();
                        if (direcao == 'A') {
                            selecionado = (selecionado == 0) ? opcoes.length - 1 : selecionado - 1;
                        } else if (direcao == 'B') {
                            selecionado = (selecionado + 1) % opcoes.length;
                        }
                    }
                }
            }
        } finally {
            terminal.puts(Capability.cursor_normal);
            terminal.flush();
        }
    }

    public void exibirMensagem(String titulo, String mensagem) {
        // "\\R" divide o texto em qualquer tipo de quebra de linha (\n ou \r\n)
        desenharCaixa(titulo, mensagem.split("\\R", -1));
        aguardarEnter();
    }

    public void aguardarEnter() {
        escreverLinha("Pressione ENTER para continuar…");
        int ch;
        do {
            ch = lerTecla();
        } while (ch != '\r' && ch != '\n' && ch != -1);
    }

    public String lerEntrada(String titulo, String rotulo) {
        desenharCaixa(titulo, rotulo);

        int colunaInicial = rotulo.length() + 2;
        int tamanhoMaximo = Math.max(1, LARGURA_CAIXA - colunaInicial);
        StringBuilder entrada = new StringBuilder();

        moverCursor(colunaInicial, 1);
        while (true) {
            int ch = lerTecla();
            if (ch == -1 || ch == '\r' || ch == '\n') {
                return entrada.toString().trim();
            }

            if (ch == TECLA_ESC) {
                // Ignora teclas especiais (como setas) para não imprimir "[A" no texto
                descartarEsc();
            } else if ((ch == TECLA_BACKSPACE || ch == TECLA_DEL) && !entrada.isEmpty()) {
                // Backspace chega como '\b' no Windows e DEL ('\u007F') no Linux/macOS
                // recua o cursor, sobrescreve com espaço e posiciona novamente
                entrada.deleteCharAt(entrada.length() - 1);
                int col = colunaInicial + entrada.length();
                moverCursor(col, 1);
                terminal.writer().print(' ');
                moverCursor(col, 1);
                terminal.flush();
            } else if (!Character.isISOControl(ch) && entrada.length() < tamanhoMaximo) {
                // Aceita apenas caracteres que da para imprimir, ignorando teclas tipo tab, ctrl, etc
                entrada.append((char) ch);
                terminal.writer().print((char) ch);
                terminal.flush();
            }
        }
    }

    public void exibirTabela(String titulo, String[] cabecalhos, List<String[]> linhas) {
        // Calcula a largura mínima de cada coluna considerando cabeçalho e todas as células
        int[] larguras = new int[cabecalhos.length];
        for (int i = 0; i < cabecalhos.length; i++) {
            larguras[i] = cabecalhos[i].length();
        }
        for (String[] linha : linhas) {
            for (int i = 0; i < Math.min(cabecalhos.length, linha.length); i++) {
                larguras[i] = Math.max(larguras[i], linha[i].length());
            }
        }

        // Largura interna entre as bordas externas "│ … │": cada coluna soma 2 espaços de margem + 1 separador "│" menos 1 na última borda
        int larguraInterna = cabecalhos.length * 3 - 1;
        for (int w : larguras) {
            larguraInterna += w;
        }
        // Se o título for maior que a tabela, estica a última coluna para manter as bordas alinhadas
        if (larguraInterna < titulo.length() + 4) {
            larguras[larguras.length - 1] += (titulo.length() + 4 - larguraInterna);
            larguraInterna = titulo.length() + 4;
        }

        limparTela();
        escreverLinha("╭─ " + titulo + " " + "─".repeat(larguraInterna - titulo.length() - 3) + "╮");

        StringBuilder cab = new StringBuilder("│");
        for (int i = 0; i < cabecalhos.length; i++) {
            cab.append(" ").append(centralizar(cabecalhos[i], larguras[i])).append(" │");
        }
        escreverLinha(cab.toString());
        escreverLinha(divisoria("├", "┼", "┤", larguras));

        for (String[] linha : linhas) {
            StringBuilder sb = new StringBuilder("│");
            for (int i = 0; i < cabecalhos.length; i++) {
                String celula = i < linha.length ? linha[i] : "";
                sb.append(" ").append(ajustar(celula, larguras[i])).append(" │");
            }
            escreverLinha(sb.toString());
        }

        escreverLinha(divisoria("╰", "┴", "╯", larguras));
        aguardarEnter();
    }

    private void desenharCaixa(String titulo, String... linhas) {
        limparTela();
        String topo = "─ " + ajustar(titulo, Math.min(titulo.length(), LARGURA_CAIXA - 4)) + " ";
        escreverLinha("╭" + topo + "─".repeat(LARGURA_CAIXA - topo.length()) + "╮");
        for (String linha : linhas) {
            escreverLinha("│" + ajustar(" " + linha, LARGURA_CAIXA) + "│");
        }
        escreverLinha("╰" + "─".repeat(LARGURA_CAIXA) + "╯");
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
        if (texto.length() > largura) {
            return texto.substring(0, largura - 1) + "…";
        }
        return texto + " ".repeat(largura - texto.length());
    }

    private static String centralizar(String texto, int largura) {
        int espaco = largura - texto.length();
        return " ".repeat(espaco / 2) + texto + " ".repeat(espaco - espaco / 2);
    }

    private void limparTela() {
        // Volta para o canto superior esquerdo e apaga até o fim da tela,
        // evitando empurrar telas anteriores para o histórico de rolagem.
        // Acho que é assim que o Console.Clear() do C# funciona
        terminal.puts(Capability.cursor_home);
        terminal.puts(Capability.clr_eos);
    }

    private void moverCursor(int coluna, int linha) {
        // No JLine, cursor_address recebe primeiro a linha e depois a coluna (ambos começando em 0)
        terminal.puts(Capability.cursor_address, linha, coluna);
        terminal.flush();
    }

    private void escreverLinha(String texto) {
        terminal.writer().println(texto);
        terminal.flush();
    }

    private int lerTecla() {
        try {
            return leitor.read();
        } catch (IOException e) {
            return -1;
        }
    }

    // Espera por até 10ms se existe outro caractere vindo logo após o ESC,
    // diferenciando a tecla ESC sozinha de uma sequência de seta ou tecla especial
    private boolean temMaisTeclas() {
        try {
            return leitor.peek(10) >= 0;
        } catch (IOException e) {
            return false;
        }
    }

    // Consome os caracteres restantes de uma sequência ANSI
    // que sempre termina em um caractere entre '@' e '~'
    private void descartarEsc() {
        while (temMaisTeclas()) {
            int b = lerTecla();
            if (b != '[' && b != 'O' && b >= '@' && b <= '~') {
                break;
            }
        }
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
