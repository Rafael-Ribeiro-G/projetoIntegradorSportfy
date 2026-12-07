package com.example.sportfy.fragments;

import android.app.Dialog;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.graphics.Color;
import android.view.Gravity;
import androidx.annotation.NonNull;
import androidx.fragment.app.DialogFragment;
import com.bumptech.glide.Glide;

/** Tela cheia para imagem remota da CAPA do evento. */
public class FotoEventoApiDialogFragment extends DialogFragment {
    public static FotoEventoApiDialogFragment novaInstancia(String url) {
        FotoEventoApiDialogFragment f = new FotoEventoApiDialogFragment();
        Bundle b = new Bundle(); b.putString("url", url); f.setArguments(b); return f;
    }

    @NonNull @Override public Dialog onCreateDialog(Bundle savedInstanceState) {
        Dialog d = new Dialog(requireContext(), android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        FrameLayout frame = new FrameLayout(requireContext());
        frame.setBackgroundColor(Color.BLACK);
        ImageView imagem = new ImageView(requireContext());
        imagem.setScaleType(ImageView.ScaleType.FIT_CENTER);
        frame.addView(imagem, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        TextView fechar = new TextView(requireContext());
        fechar.setText("✕  Fechar"); fechar.setTextColor(Color.WHITE);
        fechar.setTextSize(17); fechar.setGravity(Gravity.CENTER);
        int pad = (int)(16 * getResources().getDisplayMetrics().density);
        fechar.setPadding(pad, pad, pad, pad);
        FrameLayout.LayoutParams layout = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.END);
        layout.topMargin = (int)(35 * getResources().getDisplayMetrics().density);
        frame.addView(fechar, layout);
        fechar.setOnClickListener(v -> dismiss());
        d.setContentView(frame);
        String url = requireArguments().getString("url");
        if (url != null) Glide.with(this).load(url).fitCenter().into(imagem);
        return d;
    }
}
