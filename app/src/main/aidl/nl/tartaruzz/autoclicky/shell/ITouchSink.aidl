package nl.tartaruzz.autoclicky.shell;

/** Receives the raw kernel events of a touchscreen. */
oneway interface ITouchSink {
    void onEvents(int device, in byte[] events);
}
