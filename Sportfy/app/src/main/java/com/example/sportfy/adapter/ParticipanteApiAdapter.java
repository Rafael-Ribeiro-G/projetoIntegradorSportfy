package com.example.sportfy.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.example.sportfy.R;
import com.example.sportfy.api.dto.ParticipanteApiResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Participantes reais; tocar em uma linha abre o perfil publico da pessoa. */
public class ParticipanteApiAdapter extends RecyclerView.Adapter<ParticipanteApiAdapter.Holder> {
    public interface OnParticipanteClickListener {
        void aoClicar(ParticipanteApiResponse participante);
    }
    private final List<ParticipanteApiResponse> dados = new ArrayList<>();
    @Nullable private final OnParticipanteClickListener onClick;

    public ParticipanteApiAdapter() { this(null); }
    public ParticipanteApiAdapter(@Nullable OnParticipanteClickListener onClick) {
        this.onClick = onClick;
    }

    public void atualizar(List<ParticipanteApiResponse> novos) {
        dados.clear();
        if (novos != null) dados.addAll(novos);
        notifyDataSetChanged();
    }
    @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        return new Holder(LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_participante, parent, false));
    }
    @Override public void onBindViewHolder(@NonNull Holder holder, int position) {
        ParticipanteApiResponse p = dados.get(position);
        String nome = p.nome == null || p.nome.trim().isEmpty() ? "Participante" : p.nome.trim();
        holder.nome.setText(p.criador ? nome + " • Organizador" : nome);
        String[] partes = nome.split("\\s+");
        String iniciais = partes[0].substring(0, 1)
                + (partes.length > 1 ? partes[partes.length - 1].substring(0, 1) : "");
        holder.iniciais.setText(iniciais.toUpperCase(new Locale("pt", "BR")));
        holder.foto.setVisibility(View.GONE);
        holder.iniciais.setVisibility(View.VISIBLE);
        Glide.with(holder.foto).clear(holder.foto);
        if (p.fotoUrl != null && (p.fotoUrl.startsWith("https://") || p.fotoUrl.startsWith("http://"))) {
            Glide.with(holder.foto).load(p.fotoUrl).centerCrop().into(holder.foto);
            holder.foto.setVisibility(View.VISIBLE);
            holder.iniciais.setVisibility(View.GONE);
        }
        boolean navegavel = onClick != null && p.id != null && !p.id.trim().isEmpty();
        holder.itemView.setClickable(navegavel);
        holder.itemView.setFocusable(navegavel);
        holder.itemView.setOnClickListener(navegavel ? v -> onClick.aoClicar(p) : null);
    }
    @Override public void onViewRecycled(@NonNull Holder holder) {
        Glide.with(holder.foto).clear(holder.foto);
        super.onViewRecycled(holder);
    }
    @Override public int getItemCount() { return dados.size(); }
    static class Holder extends RecyclerView.ViewHolder {
        final TextView nome, iniciais;
        final ImageView foto;
        Holder(@NonNull View v) {
            super(v);
            nome = v.findViewById(R.id.txtNomeParticipante);
            iniciais = v.findViewById(R.id.txtAvatarParticipante);
            foto = v.findViewById(R.id.imgFotoParticipante);
        }
    }
}
