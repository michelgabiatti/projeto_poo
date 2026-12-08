package com.projeto.Genericos;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public class Repositorio<T extends Dominio> {

    private final Path arquivo;
    private final Class<T> tipo;
    private final List<T> objetos = new ArrayList<>();

    public Repositorio(Path arquivo, Class<T> tipo) throws IOException {
        this.arquivo = Objects.requireNonNull(arquivo, "arquivo nao pode ser nulo")
                .toAbsolutePath()
                .normalize();
        this.tipo = Objects.requireNonNull(tipo, "tipo nao pode ser nulo");
        if (this.arquivo.getFileName() == null) {
            throw new IllegalArgumentException("arquivo deve apontar para um arquivo");
        }
        carregar();
    }

    public void adicionar(T objeto) throws IOException {
        T objetoValidado = Objects.requireNonNull(objeto, "objeto nao pode ser nulo");
        if (!tipo.isInstance(objetoValidado)) {
            throw new IllegalArgumentException("objeto nao corresponde ao tipo do repositorio");
        }

        List<T> atualizados = new ArrayList<>(objetos);
        atualizados.add(objetoValidado);
        persistir(atualizados);
        objetos.add(objetoValidado);
    }

    public List<T> listar() {
        return List.copyOf(objetos);
    }

    public boolean remover(T objeto) throws IOException {
        if (!objetos.contains(objeto)) {
            return false;
        }

        List<T> atualizados = new ArrayList<>(objetos);
        atualizados.remove(objeto);
        persistir(atualizados);
        objetos.remove(objeto);
        return true;
    }

    public void limpar() throws IOException {
        persistir(List.of());
        objetos.clear();
    }

    private void carregar() throws IOException {
        if (!Files.exists(arquivo)) {
            return;
        }

        try (ObjectInputStream entrada = new ObjectInputStream(Files.newInputStream(arquivo))) {
            Object conteudo = entrada.readObject();
            if (!(conteudo instanceof List<?> lista)) {
                throw new IOException("o arquivo nao contem uma lista de objetos");
            }

            for (Object objeto : lista) {
                if (!tipo.isInstance(objeto)) {
                    throw new IOException("o arquivo contem um objeto incompativel com " + tipo.getName());
                }
                objetos.add(tipo.cast(objeto));
            }
        } catch (ClassNotFoundException e) {
            throw new IOException("nao foi possivel carregar os objetos do arquivo", e);
        }
    }

    private void persistir(List<T> dados) throws IOException {
        Path diretorio = arquivo.getParent();
        Files.createDirectories(diretorio);
        Path temporario = Files.createTempFile(diretorio, "repo-", ".tmp");

        try {
            try (ObjectOutputStream saida = new ObjectOutputStream(Files.newOutputStream(temporario))) {
                saida.writeObject(dados);
            }

            try {
                Files.move(temporario, arquivo, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporario, arquivo, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporario);
        }
    }
}
