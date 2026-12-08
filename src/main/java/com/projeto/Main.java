package com.projeto;

import java.io.EOFException;
import java.io.IOException;

import com.projeto.ui.ConsoleUI;

public class Main {
    public static void main(String[] args) {
        try (ConsoleUI ui = new ConsoleUI()) {
            String[] opcoes = {
                "Cadastrar voo",
                "Cadastrar passageiro",
                "Registrar venda",
                "Consultar vendas",
                "Cancelar venda",
                "Exibir resumo por voo",
                "Sair"
            };

            while (true) {
                int escolha = ui.exibirMenu("Sweet Flight - Sistema de Vendas", opcoes);
                switch (escolha) {
                    case 0 -> ui.exibirMensagem("Cadastrar voo", "Em implementação.");
                    case 1 -> ui.exibirMensagem("Cadastrar passageiro", "Em implementação.");
                    case 2 -> ui.exibirMensagem("Registrar venda", "Em implementação.");
                    case 3 -> ui.exibirMensagem("Consultar vendas", "Em implementação.");
                    case 4 -> ui.exibirMensagem("Cancelar venda", "Em implementação.");
                    case 5 -> ui.exibirMensagem("Resumo por voo", "Em implementação.");
                    case 6 -> {
                        return;
                    }
                }
            }
        } catch (EOFException e) {
            // A entrada acabou antes de uma confirmação. O try já fechou o terminal.
        } catch (IOException e) {
            System.err.println("Erro no terminal: " + e.getMessage());
        }
    }
}
