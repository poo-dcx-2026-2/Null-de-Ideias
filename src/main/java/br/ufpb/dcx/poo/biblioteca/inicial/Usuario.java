package br.ufpb.dcx.poo.biblioteca.inicial;

import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import br.ufpb.dcx.poo.biblioteca.contrato.EmprestimoService;
import br.ufpb.dcx.poo.biblioteca.contrato.ReservaView;
import br.ufpb.dcx.poo.biblioteca.contrato.UsuarioView;
import br.ufpb.dcx.poo.biblioteca.contrato.excecoes.ExemplarIndisponivelException;
import br.ufpb.dcx.poo.biblioteca.contrato.excecoes.LimiteDeEmprestimosExcedidoException;
import br.ufpb.dcx.poo.biblioteca.contrato.excecoes.RecursoNaoEncontradoException;
import br.ufpb.dcx.poo.biblioteca.contrato.excecoes.UsuarioInativoException;

public class Usuario {

    private final String matricula;
    private String nome;
    private boolean ativo = true;
    private final List<Emprestimo> emprestimos = new ArrayList<>();
    private LocalDate dataFimSuspensao;
    private LocalDate dataDeNascimento;

    public Usuario(String matricula, String nome) {
        this.matricula = matricula;
        this.nome = nome;
    }

    public String getMatricula() {
        return matricula;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public LocalDate getDataDeNascimento() {
        return dataDeNascimento;
    }

    public void setDataDeNascimento(LocalDate dataDeNascimento) {
        this.dataDeNascimento = dataDeNascimento;
    }
    public int getIdade(LocalDate data){
        if(this.dataDeNascimento == null || data == null){
            return 0;
        }
        return Period.between(this.dataDeNascimento, data).getYears();
    }

    public List<Emprestimo> getEmprestimos() {
        return Collections.unmodifiableList(emprestimos);
    }
    public boolean estaSuspenso(LocalDate data) {
        return dataFimSuspensao != null
                && data.isBefore(dataFimSuspensao);
    }
    public void aplicarSuspensao(long diasAtraso, LocalDate data) {
        if (diasAtraso > 0) {
            this.dataFimSuspensao = data.plusDays(diasAtraso);
        }
    }

    public int emprestimosAtivos() {
        int ativos = 0;
        for (Emprestimo emprestimo : emprestimos) {
            if (emprestimo.estaAtivo()) {
                ativos++;
            }
        }
        return ativos;
    }


    public Emprestimo emprestar(String id, Exemplar exemplar, LocalDate data)
            throws UsuarioInativoException, ExemplarIndisponivelException, LimiteDeEmprestimosExcedidoException,RecursoNaoEncontradoException{

        if (!ativo) {
            throw new UsuarioInativoException("Usuário inativo: " + matricula);
        }
        if (estaSuspenso(data)) {
            throw new UsuarioInativoException(
                    "Usuário está suspenso e não pode realizar empréstimos."
            );
        }

        if (!exemplar.podeSerEmprestadoA(this,data)) {
            throw new ExemplarIndisponivelException("Exemplar indisponível: " + exemplar.getTombo());
        }
        if (emprestimosAtivos() >= EmprestimoService.LIMITE_DE_EMPRESTIMOS) {
            throw new LimiteDeEmprestimosExcedidoException("Limite atingido: " + matricula);
        }

        Emprestimo emprestimo = new Emprestimo(id, this, exemplar, data);

        emprestimos.add(emprestimo);

        exemplar.marcarComoEmprestado();
        return emprestimo;
    }


    public void setAtivo(boolean ativo) {
        this.ativo = ativo;
    }


    public UsuarioView paraView() {
        return new UsuarioView(matricula, nome, ativo, emprestimosAtivos());
    }

    public void devolver(String tombo, LocalDate data) throws RecursoNaoEncontradoException {
        for (Emprestimo emprestimo : emprestimos) {
            if (emprestimo.estaAtivo() && emprestimo.getExemplar().temTombo(tombo)) {
                long diasAtraso = emprestimo.diasDeAtrasoEm(data);

                if (diasAtraso > 0) {
                    aplicarSuspensao(diasAtraso, data);
                }

                emprestimo.registrarDevolucao(data);
                emprestimo.getExemplar().marcarComoDisponivel();
                return;
            }
        }
        throw new RecursoNaoEncontradoException("Empréstimo ativo não encontrado para o tombo: " + tombo);
    }

    boolean temEmprestimoAtivoDe(String tombo) {
        for (Emprestimo emprestimo : emprestimos) {
            if (emprestimo.estaAtivo() && emprestimo.getExemplar().temTombo(tombo)) {
                return true;
            }
        }
        return false;
    }

    private final List<Reserva> reservas = new ArrayList<>();

    public List<Reserva> getReservas() {
        return Collections.unmodifiableList(reservas);
    }

    void adicionarReserva(Reserva reserva) {
        reservas.add(reserva);
    }

    void removerReserva(Reserva reserva) {
        reservas.remove(reserva);
    }

    public boolean temReservaPara(String codigoDoItem) {
        for (Reserva reserva : reservas) {
            if (reserva.getCodigoDoItem().equals(codigoDoItem)) {
                return true;
            }
        }
        return false;
    }

    public List<ReservaView> listarReservas() {
        List<ReservaView> resultado = new ArrayList<>();
        for (Reserva reserva : reservas) {
            resultado.add(reserva.paraView());
        }
        return resultado;
    }

    public LocalDate getDataFimSuspensao() {
        return dataFimSuspensao;
    }

    void restaurarSuspensao(LocalDate dataFimSuspensao){
        this.dataFimSuspensao = dataFimSuspensao;
    }

    void restaurarEmprestimo(Emprestimo emprestimo){
        this.emprestimos.add(emprestimo);
    }
}