package br.ufpb.dcx.poo.biblioteca.inicial;

import java.text.Collator;
import java.util.*;

import br.ufpb.dcx.poo.biblioteca.contrato.AcervoService;
import br.ufpb.dcx.poo.biblioteca.contrato.ExemplarView;
import br.ufpb.dcx.poo.biblioteca.contrato.ItemView;
import br.ufpb.dcx.poo.biblioteca.contrato.excecoes.DadosInvalidosException;
import br.ufpb.dcx.poo.biblioteca.contrato.excecoes.OperacaoNaoPermitidaException;
import br.ufpb.dcx.poo.biblioteca.contrato.excecoes.RecursoDuplicadoException;
import br.ufpb.dcx.poo.biblioteca.contrato.excecoes.RecursoNaoEncontradoException;

public class AcervoEmMemoria implements AcervoService {

    private final Map<String, Item> itens = new HashMap<>();

    @Override
    public void cadastrarItem(String codigo, String titulo, String autoria,
                              String categoria, int ano)
            throws RecursoDuplicadoException {

        exigirTextoPreenchido(codigo, "codigo");
        exigirTextoPreenchido(titulo, "titulo");

        if (itens.containsKey(codigo)) {
            throw new RecursoDuplicadoException("Já existe item com o código " + codigo);
        }
        itens.put(codigo, new Item(codigo, titulo, autoria, categoria, ano));
    }

    @Override
    public ItemView buscarItem(String codigo) throws RecursoNaoEncontradoException {
        exigirTextoPreenchido(codigo, "codigo");
        Item item = buscarItemOuFalhar(codigo);
        return item.paraView();
    }

    @Override
    public List<ItemView> listarItens() {
        List<ItemView> resultado = new ArrayList<>();
        for (Item item : itens.values()) {
            resultado.add(item.paraView());
        }
        Collator collator = Collator.getInstance(new Locale("pt", "BR"));
        resultado.sort((a, b) -> collator.compare(a.titulo(),b.titulo()));
        return resultado;
    }

    @Override
    public List<ItemView> buscarPorTitulo(String trecho){
        exigirTextoPreenchido(trecho, "trecho");
        List<ItemView> resultado = new ArrayList<>();
        for (Item item : itens.values()) {
            if (item.tituloContem(trecho)) {
                resultado.add(item.paraView());
            }
        }
        return resultado;

    }

    @Override
    public List<ItemView> buscarPorCategoria(String categoria) {
        exigirTextoPreenchido(categoria, "categoria");
        List<ItemView> resultado = new ArrayList<>();
        for (Item item : itens.values()) {
            if (item.temCategoria(categoria)) {
                resultado.add(item.paraView());
            }
        }
        ordenarPorTitulo(resultado);
        return resultado;
    }

    private static void ordenarPorTitulo(List<ItemView> visoes) {
        Collator collator = Collator.getInstance(new Locale("pt", "BR"));
        visoes.sort((a, b) -> collator.compare(a.titulo(), b.titulo()));
    }

    @Override
    public void adicionarExemplar(String codigoDoItem, String tombo)
            throws RecursoNaoEncontradoException, RecursoDuplicadoException{
        exigirTextoPreenchido(codigoDoItem, "codigo do item");
        exigirTextoPreenchido(tombo, "tombo");
        Item item = buscarItemOuFalhar(codigoDoItem);
        for (Item outro : itens.values()) {
            if (outro.exemplarComTombo(tombo)) {
                throw new RecursoDuplicadoException("Já existe exemplar com o tombo " + tombo);
            }
        }

        item.adicionarExemplar(new Exemplar(tombo, item));

    }

    Collection<Item> todosOsItens() {
        return itens.values();
    }

    Item buscarItemOuFalhar(String codigoDoItem) throws RecursoNaoEncontradoException {
        Item item = localizar(codigoDoItem);
        if (item == null) {
            throw new RecursoNaoEncontradoException("Item não encontrado: " + codigoDoItem);
        }
        return item;
    }

    @Override
    public List<ExemplarView> listarExemplares(String codigoDoItem)
            throws RecursoNaoEncontradoException {
        exigirTextoPreenchido(codigoDoItem, "codigo do item");
        Item item = buscarItemOuFalhar(codigoDoItem);

        List<ExemplarView> listaDeExemplares = new ArrayList<>();

        for (Exemplar exemplarAtual : item.getExemplares()) {
            listaDeExemplares.add(exemplarAtual.paraView());
        }

        listaDeExemplares.sort(Comparator.comparing(ExemplarView::tombo));

        return listaDeExemplares;
    }

    @Override
    public void baixarExemplar(String tombo)
            throws RecursoNaoEncontradoException, OperacaoNaoPermitidaException {
        exigirTextoPreenchido(tombo, "tombo");
        for (Item item : itens.values()) {
            Exemplar exemplar = item.buscarExemplar(tombo);
            if (exemplar != null) {
                exemplar.baixar();
                return;
            }
        }
        throw new RecursoNaoEncontradoException("Exemplar não encontrado: " + tombo);
    }

    Exemplar buscarExemplarOuFalhar(String tombo) throws RecursoNaoEncontradoException {
        exigirTextoPreenchido(tombo, "tombo");
        for (Item item : itens.values()) {
            Exemplar exemplar = item.buscarExemplar(tombo);
            if (exemplar != null) {
                return exemplar;
            }
        }
        throw new RecursoNaoEncontradoException("Exemplar não encontrado: " + tombo);
    }

    private Item localizar(String codigo) {
        return itens.get(codigo);
    }

    private static void exigirTextoPreenchido(String valor, String campo) {
        if (valor == null || valor.isBlank()) {
            throw new DadosInvalidosException("O campo " + campo + " é obrigatório.");
        }
    }


}