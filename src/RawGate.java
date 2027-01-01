package dev.dykomenko.flashcatch;

/** The display never authorizes a shot. Fetch a new hardware snapshot on every call. */
final class RawGate {
    static final String OFF="Электронный затвор выключен";
    static final String UNKNOWN="Нет подтверждения от камеры";
    static final String UNSUPPORTED="Бесшумная съёмка недоступна";
    interface CameraPort {
        State read();
        void expose();
    }
    static final class State {
        boolean supported, silent;
        String drive,format,scene;
        int numerator,denominator;
        String reason(boolean raw){
            if(!supported)return UNSUPPORTED;
            if(!"single".equals(drive))return "Выберите одиночную съёмку";
            if(raw && !"raw".equals(format))return "Выберите качество RAW без JPEG";
            if(!"manual-exposure".equals(scene) && !"shutter-speed".equals(scene)
                && !"aperture-priority".equals(scene) && !"program-auto".equals(scene))
                return "Проверьте режим P / A / S / M";
            if(numerator<=0 || denominator<=0 || numerator>30L*denominator)
                return "Нужна выдержка до 30 с без BULB";
            if(!silent)return OFF;
            return null;
        }
    }
    static String check(CameraPort port){
        return check(port,true);
    }
    static String check(CameraPort port,boolean raw){
        try{return port.read().reason(raw);}
        catch(Throwable e){return UNKNOWN;}
    }
    static String photo(CameraPort port,Run r){
        if(!r.photoMode() || !r.busy || !r.armed || r.exit || r.fault!=null)
            return "Спуск запрещён";
        String error=check(port,false);
        if(error!=null)return error;
        try{port.expose();return null;}
        catch(Throwable e){return "Ошибка спуска";}
    }
    static String fire(CameraPort port,Run r,long now){
        if(r.mode!=Run.RAW || !r.armed || r.exit || r.pending() || r.fault!=null)
            return "RAW остановлен";
        String error=check(port);
        if(error!=null){r.arm(false);return error;}
        r.busy=true;r.fired=now;
        try{port.expose();return null;}
        catch(Throwable e){r.busy=false;r.arm(false);return "Ошибка спуска RAW";}
    }
}
