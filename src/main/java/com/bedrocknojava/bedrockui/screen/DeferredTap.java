package com.bedrocknojava.bedrockui.screen;

/** Implementado por toda tela de inventário (via mixin): toque guardado até o dedo sair. */
public interface DeferredTap {
    /** Guarda o toque se for fora dos slots. Devolve true se guardou (o Java não deve tratar agora). */
    boolean bedrockui$deferTap(double x, double y, int button);

    /** Arrasto com um toque guardado: rola a lista. Devolve true se tratou. */
    boolean bedrockui$deferredDrag(double x, double y, int button, double dy);
}
