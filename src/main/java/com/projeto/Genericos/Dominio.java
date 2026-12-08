package com.projeto.Genericos;

import java.io.Serializable;
import java.util.List;

public interface Dominio extends Serializable {

    public List<String> descreverEntidade();

    public List<String> descreverObjeto();
}
