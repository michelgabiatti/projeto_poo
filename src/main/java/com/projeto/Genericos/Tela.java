package com.projeto.Genericos;

import java.util.List;

import org.jline.keymap.BindingReader;
import org.jline.keymap.KeyMap;
import org.jline.terminal.Terminal;
import org.jline.utils.InfoCmp;

public abstract class Tela {

    private final Terminal terminal;
    private final BindingReader leitor;
    private final List<Dominio> opcoes;

    public Tela(Terminal terminal, List<Dominio> opcoes) {
        this.terminal = terminal;
        this.leitor = new BindingReader(terminal.reader());
        this.opcoes = opcoes;
    }

    public String lerTecla(int selecionado) {

        KeyMap<String> mapaTeclas = new KeyMap<>();

        mapaTeclas.bind("CIMA", "\033[A", "\033OA");
        mapaTeclas.bind("BAIXO", "\033[B", "\033OB");
        mapaTeclas.bind("ENTER", "\r", "\n");

        String tecla = leitor.readBinding(mapaTeclas);

        if (null != tecla) {
            switch (tecla) {
                case "CIMA" -> {
                    selecionado--;
                    if (selecionado < 0) {
                        return String.valueOf(opcoes.size() - 1);
                    }
                }
                case "BAIXO" -> {
                    selecionado++;
                    if (selecionado >= opcoes.size()) {
                        return "0";
                    }
                }
                case "ENTER" -> {
                    if (selecionado == opcoes.size() - 1) {
                        return "enter";
                    }
                }
                default -> {
                }
            }
        }
        return String.valueOf(selecionado);
    }

    public void escrever(String texto) {
        terminal.writer().println(texto);
        terminal.flush();
    }

    public void limparTela() {
        terminal.puts(InfoCmp.Capability.clear_screen);
        terminal.flush();
    }

    public void pausar() {
        escrever("Pressione qualquer tecla para continuar...");
        leitor.readCharacter();
    }

    public String tabela() {
        List<String> entidades = opcoes.getFirst().descreverEntidade();
        int minCelula = 10;

        int[] tmCelulas = new int[entidades.size()];
        for (String s : entidades) {
            int i = 0;
            i++;
            int t = s.length();
            if (t > minCelula) {
                tmCelulas[i] = t;
            } else {
                tmCelulas[i] = minCelula;
            }
        }

        String linha = "";
        for (int i = 0; i < tmCelulas.length; i++) {
            linha = linha.concat("+");
            linha = linha.concat("-".repeat(tmCelulas[i]));
        }
        escrever(linha);

        String cabecario = "";
        for (int i = 0; i < tmCelulas.length; i++) {
            cabecario = cabecario.concat("|");
            cabecario = cabecario.concat(entidades.get(i));
            if (tmCelulas[i] < minCelula) {
                cabecario = cabecario.concat(" ".repeat(minCelula - tmCelulas[i]));
            }
        }
        escrever(cabecario);
        escrever(linha);

        for (int j = 0; j < tmCelulas.length; j++) {
            String dados = "";
            for (int i = 0; i < tmCelulas.length; i++) {
                dados = dados.concat("|");
                dados = dados.concat(opcoes.get(j).descreverObjeto().get(i));
                if (tmCelulas[i] < minCelula) {
                    dados = dados.concat(" ".repeat(minCelula - tmCelulas[i]));
                }
            }
            escrever(dados);
        }
        escrever(linha);

        return "";
    }
}
