package br.ufpb.dcx.poo.biblioteca.inicial;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import br.ufpb.dcx.poo.biblioteca.contrato.ItemView;
import br.ufpb.dcx.poo.biblioteca.contrato.RelatorioService;
import br.ufpb.dcx.poo.biblioteca.contrato.StatusExemplar;
import br.ufpb.dcx.poo.biblioteca.contrato.UsuarioView;
import br.ufpb.dcx.poo.biblioteca.contrato.excecoes.BibliotecaException;
import br.ufpb.dcx.poo.biblioteca.contrato.excecoes.DadosInvalidosException;
import br.ufpb.dcx.poo.biblioteca.contrato.excecoes.PersistenciaException;
import br.ufpb.dcx.poo.biblioteca.persistencia.LinhaDeItem;


public class RelatoriosEmMemoria implements RelatorioService {

    private static final Comparator<Map.Entry<Item, Long>> MAIS_EMPRESTADOS_PRIMEIRO =
            Map.Entry.<Item, Long>comparingByValue(Comparator.reverseOrder())
                    .thenComparing(entrada -> entrada.getKey().getTitulo(), String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(entrada -> entrada.getKey().getCodigo());

    private final Supplier<AcervoEmMemoria> fonteDoAcervo;
    private final UsuariosEmMemoria usuarios;

    public RelatoriosEmMemoria(Supplier<AcervoEmMemoria> fonteDoAcervo, UsuariosEmMemoria usuarios) {
        this.fonteDoAcervo = fonteDoAcervo;
        this.usuarios = usuarios;
    }

    @Override
    public List<ItemView> itensMaisEmprestados(int n) {
        if (n <= 0) {
            throw new DadosInvalidosException("A quantidade de itens deve ser maior que zero.");
        }
        return contarEmprestimosPorItem().entrySet().stream()
                .sorted(MAIS_EMPRESTADOS_PRIMEIRO)
                .limit(n)
                .map(entrada -> entrada.getKey().paraView())
                .toList();
    }

    @Override
    public Map<String, Long> emprestimosPorCategoria() {
        return todosOsEmprestimos()
                .map(emprestimo -> emprestimo.getExemplar().getItem().getCategoria())
                .filter(Objects::nonNull)
                .map(categoria -> categoria.toLowerCase(Locale.ROOT))
                .collect(Collectors.groupingBy(categoria -> categoria, TreeMap::new, Collectors.counting()));
    }

    @Override
    public List<UsuarioView> usuariosComAtraso(LocalDate data) {
        if (data == null) {
            throw new DadosInvalidosException("O campo data é obrigatório.");
        }
        return usuarios.todos().stream()
                .filter(usuario -> usuario.getEmprestimos().stream()
                        .anyMatch(emprestimo -> emprestimo.estaAtrasadoEm(data)))
                .sorted(Comparator.comparing(Usuario::getMatricula))
                .map(Usuario::paraView)
                .toList();
    }

    @Override
    public double taxaDeOcupacaoDoAcervo() {
        List<Exemplar> emCirculacao = fonteDoAcervo.get().todosOsItens().stream()
                .flatMap(item -> item.getExemplares().stream())
                .filter(exemplar -> exemplar.getStatus() != StatusExemplar.INDISPONIVEL)
                .toList();

        long emprestados = emCirculacao.stream()
                .filter(exemplar -> exemplar.getStatus() == StatusExemplar.EMPRESTADO)
                .count();

        return emCirculacao.isEmpty() ? 0.0 : (double) emprestados / emCirculacao.size();
    }

    @Override
    public int importarItensEmLote(Path arquivo) throws PersistenciaException {
        if (arquivo == null) {
            throw new DadosInvalidosException("O campo arquivo é obrigatório.");
        }

        List<String> linhas;
        try {
            linhas = Files.readAllLines(arquivo, StandardCharsets.UTF_8);
        } catch (IOException e) {
            PersistenciaException ex = new PersistenciaException("Não foi possível ler " + arquivo);
            ex.initCause(e);
            throw ex;
        }

        // Fase 1: lê e valida tudo, sem tocar no acervo (tudo ou nada).
        AcervoEmMemoria acervo = fonteDoAcervo.get();
        Set<String> codigos = acervo.todosOsItens().stream()
                .map(Item::getCodigo)
                .collect(Collectors.toCollection(HashSet::new));
        List<LinhaDeItem> novos = new ArrayList<>();

        for (int i = 0; i < linhas.size(); i++) {
            String linha = linhas.get(i);
            int numero = i + 1;
            if (linha.isBlank() || (numero == 1 && ehCabecalho(linha))) {
                continue;
            }
            LinhaDeItem item = interpretarLinha(linha, numero);
            if (!codigos.add(item.codigo())) {
                throw new PersistenciaException(
                        "Linha " + numero + ": já existe item com o código " + item.codigo());
            }
            novos.add(item);
        }

        // Fase 2: cadastra.
        for (LinhaDeItem item : novos) {
            try {
                acervo.cadastrarItem(item.codigo(), item.titulo(), item.autoria(), item.categoria(), item.ano());
            } catch (BibliotecaException e) {
                PersistenciaException ex = new PersistenciaException("Item recusado pelo acervo: " + item.codigo());
                ex.initCause(e);
                throw ex;
            }
        }
        return novos.size();
    }

    private static boolean ehCabecalho(String linha) {
        return linha.strip().toLowerCase(Locale.ROOT).startsWith("codigo;");
    }

    private static LinhaDeItem interpretarLinha(String linha, int numero) throws PersistenciaException {
        String[] campos = linha.split(";", -1);
        if (campos.length != 5) {
            throw new PersistenciaException("Linha " + numero + " mal formada: " + linha);
        }
        String codigo = campos[0].strip();
        String titulo = campos[1].strip();
        if (codigo.isEmpty() || titulo.isEmpty()) {
            throw new PersistenciaException("Linha " + numero + ": código e título são obrigatórios.");
        }
        try {
            return new LinhaDeItem(codigo, titulo, campos[2].strip(), campos[3].strip(),
                    Integer.parseInt(campos[4].strip()));
        } catch (NumberFormatException e) {
            PersistenciaException ex = new PersistenciaException("Linha " + numero + ": ano inválido.");
            ex.initCause(e);
            throw ex;
        }
    }

    private Stream<Emprestimo> todosOsEmprestimos() {
        return usuarios.todos().stream()
                .flatMap(usuario -> usuario.getEmprestimos().stream());
    }

    private Map<Item, Long> contarEmprestimosPorItem() {
        return todosOsEmprestimos()
                .collect(Collectors.groupingBy(
                        emprestimo -> emprestimo.getExemplar().getItem(),
                        Collectors.counting()));
    }
}
