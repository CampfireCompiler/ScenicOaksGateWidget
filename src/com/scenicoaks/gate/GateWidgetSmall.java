package com.scenicoaks.gate;

/** 1x1 home-screen widget: stacked "Open / Gate" label. Behavior is inherited. */
public class GateWidgetSmall extends GateWidgetProvider {
    @Override
    protected int layoutRes() { return R.layout.widget_gate_small; }

    @Override
    protected int openArt() { return R.drawable.widget_open_stacked; }
}
