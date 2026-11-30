package br.ufpb.dcx.poo.biblioteca.inicial;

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
import br.ufpb.dcx.poo.biblioteca.contrato.excecoes.DadosInvalidosException;
import br.ufpb.dcx.poo.biblioteca.contrato.excecoes.PersistenciaException;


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
        throw new UnsupportedOperationException("Entrega 3: implementar importarItensEmLote");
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
