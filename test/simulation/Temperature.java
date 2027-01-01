package com.sony.scalar.sysutil.didep;
public class Temperature {
    public static class Status {
        public static final int ID_BOX=2,ID_BATTERY=1,STAT_NORMAL=1,STAT_PREHIGH=2;
        public int get(int id){return level;}
    }
    public static int level=1;
    public Status getStatus(){return new Status();}
    public void release(){}
}
