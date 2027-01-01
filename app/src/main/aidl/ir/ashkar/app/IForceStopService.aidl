package ir.ashkar.app;

interface IForceStopService {

    void destroy() = 16777114;

    void exit() = 1;

    int forceStop(in String[] packages) = 2;
}
