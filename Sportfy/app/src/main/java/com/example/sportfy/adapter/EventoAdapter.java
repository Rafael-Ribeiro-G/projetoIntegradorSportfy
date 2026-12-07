package com.example.sportfy.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.button.MaterialButton;
import com.example.sportfy.R;
import com.example.sportfy.models.Evento;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class EventoAdapter extends RecyclerView.Adapter<EventoAdapter.EventoViewHolder> {

    public interface AoClicarEvento {
        void abrirDetalhes(Evento evento);
    }

    private final List<Evento> todosEventos;
    private final List<Evento> eventosExibidos;
    private final AoClicarEvento aoClicarEvento;

    public EventoAdapter(List<Evento> eventos, AoClicarEvento aoClicarEvento) {
        this.todosEventos = new ArrayList<>(eventos);
        this.eventosExibidos = new ArrayList<>(eventos);
        this.aoClicarEvento = aoClicarEvento;
    }

    @NonNull
    @Override
    public EventoViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_evento, parent, false);

        // Mantém a correção que fizemos para a altura gigante dos cards.
        RecyclerView.LayoutParams params = new RecyclerView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        int margemPx = (int) (10 * parent.getResources().getDisplayMetrics().density);
        params.setMargins(0, 0, 0, margemPx);
        view.setLayoutParams(params);

        return new EventoViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull EventoViewHolder holder, int position) {
        Evento evento = eventosExibidos.get(position);
        holder.txtEsporte.setText(emojiEsporte(evento.getEsporte()) + "  "
                + evento.getEsporte().toUpperCase(new Locale("pt", "BR")));
        holder.txtTitulo.setText(evento.getTitulo());
        holder.txtLocal.setText("📍 " + evento.getLocal());
        holder.txtDataHorario.setText("📅 " + evento.getDataHorario());
        if (evento.isSemLimite()) {
            holder.txtParticipantes.setText(evento.getParticipantes() + " confirmados • sem limite");
            holder.txtVagas.setText("Aberto");
        } else {
            holder.txtParticipantes.setText(evento.getParticipantes() + "/"
                    + evento.getCapacidade() + " participantes");
            int vagas = evento.getVagasDisponiveis();
            holder.txtVagas.setText(vagas == 0 ? "Lotado" : vagas + " vagas");
        }
        holder.btnVerEvento.setOnClickListener(v -> aoClicarEvento.abrirDetalhes(evento));
    }

    @Override
    public int getItemCount() { return eventosExibidos.size(); }

    public void filtrar(String pesquisa, String modalidade) {
        String termo = pesquisa == null ? "" : pesquisa.trim().toLowerCase(Locale.ROOT);
        String esporte = modalidade == null ? "Todos" : modalidade;
        eventosExibidos.clear();
        for (Evento evento : todosEventos) {
            if (evento.estaEncerrado()) continue;
            boolean correspondeBusca = evento.getTitulo().toLowerCase(Locale.ROOT).contains(termo)
                    || evento.getEsporte().toLowerCase(Locale.ROOT).contains(termo)
                    || evento.getLocal().toLowerCase(Locale.ROOT).contains(termo);
            String modalidadeAtual = evento.getEsporte().toLowerCase(Locale.ROOT);
            String filtro = esporte.toLowerCase(Locale.ROOT);
            boolean correspondeEsporte = esporte.equals("Todos")
                    || modalidadeAtual.equals(filtro)
                    || (filtro.equals("futebol") && (modalidadeAtual.contains("fut") || modalidadeAtual.contains("society")))
                    || (filtro.equals("vôlei") && (modalidadeAtual.contains("vôlei") || modalidadeAtual.contains("volei")))
                    || (filtro.equals("basquete") && modalidadeAtual.contains("basquet"))
                    || (filtro.equals("corrida") && modalidadeAtual.contains("corrida"));
            if (correspondeBusca && correspondeEsporte) eventosExibidos.add(evento);
        }
        notifyDataSetChanged();
    }

    public void atualizarEventos(List<Evento> novos) {
        todosEventos.clear();
        todosEventos.addAll(novos);
        filtrar("", "Todos");
    }

    private static String emojiEsporte(String esporte) {
        if (esporte.toLowerCase(Locale.ROOT).contains("fut")) return "⚽";
        if (esporte.equalsIgnoreCase("Corrida")) return "🏃";
        if (esporte.equalsIgnoreCase("Vôlei")) return "🏐";
        if (esporte.equalsIgnoreCase("Basquete")) return "🏀";
        return "🏅";
    }

    static class EventoViewHolder extends RecyclerView.ViewHolder {
        final TextView txtEsporte, txtTitulo, txtLocal, txtDataHorario, txtParticipantes, txtVagas;
        final MaterialButton btnVerEvento;

        EventoViewHolder(@NonNull View itemView) {
            super(itemView);
            txtEsporte = itemView.findViewById(R.id.txtEsporte);
            txtTitulo = itemView.findViewById(R.id.txtTitulo);
            txtLocal = itemView.findViewById(R.id.txtLocal);
            txtDataHorario = itemView.findViewById(R.id.txtDataHorario);
            txtParticipantes = itemView.findViewById(R.id.txtParticipantes);
            txtVagas = itemView.findViewById(R.id.txtVagas);
            btnVerEvento = itemView.findViewById(R.id.btnVerEvento);
        }
    }
}
