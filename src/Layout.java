package dev.dykomenko.flashcatch;
abstract class Layout {
    static final int PANEL=0xee0b1019, W=0xfff3f6ff, MUTED=0xffbbc8dc, ACCENT=0xff78e7cd,
        AMBER=0xffffc55b, RED=0xffff8871, TRACK=0xff364356;
    abstract void box(int x,int y,int w,int h,int color);
    abstract void text(String content,int x,int baseline,int size,int limit,int align,boolean bold,int color);
    private void raw(Run r,long t){
        boolean fault=r.fault!=null, lock=r.rawBlock!=null || fault;
        int accent=lock?RED:r.armed?AMBER:ACCENT;
        box(0,0,852,54,PANEL);box(0,54,852,3,accent);
        text("FlashCatch",18,37,29,170,0,true,W);
        text(fault?"СТОП":lock?"ЗАБЛОКИРОВАНО":r.exit?"ВЫХОД":r.armed||r.busy?r.rawStage:"ГОТОВО",
            423,36,24,390,1,true,accent);
        text("ARW  "+r.rawFiles,831,37,26,202,2,true,W);
        box(0,57,852,42,PANEL);
        text((r.armed || r.busy?"":"Fn  •  ")+"RAW  β",18,86,24,204,0,true,W);
        text(lock?"Спуск запрещён":"Электронный затвор",426,86,23,375,1,true,accent);
        text(r.heat,831,86,22,195,2,false,MUTED);
        if(lock || (!r.armed && !r.busy)){
            box(46,156,760,126,PANEL);
            text(fault?r.fault:lock?r.rawBlock:"Съёмка RAW с отбором по яркости",426,207,31,718,1,true,accent);
            text(fault?"MENU  •  выход":RawGate.OFF.equals(r.rawBlock)?"↑  Включить бесшумную съёмку":
                lock?"Центр  •  повторить проверку":"Первые три кадра измеряют фон",426,253,25,718,1,false,W);
        }else if(t-r.meter.flashAt<900){
            box(225,183,402,76,PANEL);text("Вспышка",426,233,34,370,1,true,AMBER);
        }
        box(0,354,852,126,PANEL);
        text("Кадры  "+r.rawFrames,18,388,23,181,0,false,W);
        text("Яркость  "+(r.meter.last<0?"–":""+Math.round(r.meter.mean)),213,388,23,192,0,false,MUTED);
        text("Цикл  "+(r.rawPeriod>0?r.rawPeriod+" мс":"–"),420,388,23,204,0,false,MUTED);
        text("Чувств.  "+r.meter.level+"/10",831,388,23,196,2,true,accent);
        box(18,405,816,2,TRACK);
        text("Колесо  − / +",18,453,25,216,0,false,MUTED);
        text(fault?"Спуск запрещён":r.exit||(!r.armed && r.busy)?"Завершаю…":r.armed?"Центр  •  стоп":
             lock?"Центр  •  проверить":"Центр  •  начать",426,453,27,362,1,true,accent);
        text("MENU  •  выход",831,453,25,223,2,false,MUTED);
    }
    void draw(Run r,long t,String source,String note){
        if(r.mode==Run.RAW){raw(r,t);return;}
        Detector d=r.meter;
        boolean locked=r.photoMode() && r.photoBlock!=null;
        boolean flash=t-d.flashAt<740, recent=d.last>=0 && t-d.last<1000;
        String state=r.fault!=null?"ОШИБКА":r.exit?"ЗАВЕРШЕНИЕ":r.pending()?"ЗАПИСЬ":locked?"БЛОКИРОВКА":!recent?"ОЖИДАНИЕ":
            flash?"ВСПЫШКА":t<d.lockUntil?"ПАУЗА":!d.ready(t)?"КАЛИБРОВКА":r.armed?"СЪЁМКА":"ПРОБА";
        int accent=r.fault!=null || locked?RED:r.armed||flash?AMBER:ACCENT;
        box(0,0,852,54,PANEL);box(0,54,852,3,accent);
        text("FlashCatch",18,37,29,170,0,true,W);
        text(state,303,36,23,215,1,true,accent);
        text(source+"  "+(recent&&d.hz>0?Integer.toString(d.hz):"–")+" Гц",509,36,23,155,1,false,MUTED);
        text(r.mode==Run.BUFFER?"Серии  "+r.events:"Фото  "+r.count,829,37,26,214,2,true,W);
        box(0,57,852,40,PANEL);
        String mode=r.mode==Run.BOTH?"Буфер + фото":r.mode==Run.BUFFER?"Только буфер":"Только фото";
        text((r.armed?"":"Fn  •  ")+mode,18,85,23,270,0,true,W);
        if(r.buffered()){
            text(r.width>0?r.prior+"/8    "+r.width+"×"+r.height:"Запуск LV",428,85,23,265,1,false,MUTED);
            text(r.cardError?"SD • "+r.cardNote:r.saving?"Пишу на SD…":r.saved>0?"SD  •  "+r.saved+" JPEG":"",831,85,23,233,2,true,r.cardError?RED:ACCENT);
        }
        if(r.photoMode()){
            box(0,97,852,32,PANEL);
            text(locked?"Спуск заблокирован":"Электронный затвор подтверждён",426,120,20,724,1,true,locked?RED:ACCENT);
        }
        if(locked && r.fault==null && !r.exit && !r.pending()){
            box(46,156,760,126,PANEL);
            text(r.photoBlock,426,207,31,718,1,true,RED);
            text(RawGate.OFF.equals(r.photoBlock)?"↑  Включить бесшумную съёмку":"Центр  •  повторить проверку",426,253,25,718,1,false,W);
        }else if(r.fault!=null || r.exit || flash || r.pending()){
            box(50,181,752,82,PANEL);
            text(r.fault!=null?r.fault:r.exit?"Ожидание записи":r.busy?"Снимаю…":r.saving?"Сохраняю буфер…":"Вспышка",426,234,32,716,1,true,accent);
        }else if(!r.armed && note.length()>0){
            box(216,308,420,39,PANEL);text(note,426,335,22,400,1,false,AMBER);
        }
        box(0,354,852,126,PANEL);
        text("Яркость  "+(recent?""+Math.round(d.mean):"–"),20,386,23,196,0,false,MUTED);
        text("Отклик",235,386,23,112,0,false,MUTED);
        int start=338, span=230, threshold=153;
        box(start,372,span,10,TRACK);
        box(start,372,(int)Math.min(span,d.score*threshold),10,accent);
        box(start+(int)Math.min(span-3,d.peak*threshold),369,3,16,W);
        box(start+threshold,364,4,26,AMBER);
        text("Чувств.  "+d.level+" / 10",831,387,25,244,2,true,accent);
        box(18,405,816,2,TRACK);
        if(r.fault!=null){
            text("MENU  •  выход",426,452,27,818,1,true,W);
        }else{
            text("Колесо  − / +",18,453,25,222,0,false,MUTED);
            text(r.exit?"Завершаю…":r.armed?"Центр  •  стоп":locked?"Центр  •  проверить":"Центр  •  начать",426,453,28,358,1,true,accent);
            text("MENU  •  выход",831,453,25,223,2,false,MUTED);
        }
    }
}
