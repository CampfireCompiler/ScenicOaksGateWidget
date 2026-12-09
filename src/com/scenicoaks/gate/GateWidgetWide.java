package com.scenicoaks.gate;

/** Banner widgets: green "Open Gate" beside the oak, like the app header. */
public abstract class GateWidgetWide extends GateWidgetProvider {
    @Override
    protected int layoutRes() { return R.layout.widget_gate_wide; }

    @Override
    protected int openArt() { return R.drawable.widget_banner_open; }

    @Override
    protected int setupArt() { return R.drawable.widget_banner_setup; }
}
