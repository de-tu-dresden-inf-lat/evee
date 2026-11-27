package de.tu_dresden.inf.lat.evee.nemo;

public class NemoExecException extends Exception {

    public NemoExecException(String msg){
        super(msg);
    }

    public NemoExecException(String msg, Throwable e){
        super(msg, e);
    }
}
