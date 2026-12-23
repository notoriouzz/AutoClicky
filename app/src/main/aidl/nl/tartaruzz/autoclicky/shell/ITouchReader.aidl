package nl.tartaruzz.autoclicky.shell;

import nl.tartaruzz.autoclicky.shell.ITouchSink;

/** Runs with shell rights in a process started by Shizuku. It can only read touches. */
interface ITouchReader {
    /** The output of "getevent -pl". */
    String listDevices() = 1;
    void start(in String[] paths, ITouchSink sink) = 2;
    void stop() = 3;
    /** Transaction code reserved by Shizuku to end the process. */
    void destroy() = 16777114;
}
