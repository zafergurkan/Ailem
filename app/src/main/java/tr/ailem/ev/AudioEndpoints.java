package tr.ailem.ev;

import android.os.OutcomeReceiver;
import android.telecom.*;
import java.util.List;

// Only loaded on API 34+. Use the actual endpoints reported by Telecom.
final class AudioEndpoints {
    static boolean route(PhoneService service,List<CallEndpoint> list,boolean loud,int token){
        if(list==null)return false;
        CallEndpoint best=null;
        int priority=0;
        for(CallEndpoint e:list){
            int type=e.getEndpointType();
            int score=loud?(type==CallEndpoint.TYPE_SPEAKER?1:0):
                type==CallEndpoint.TYPE_WIRED_HEADSET?3:type==CallEndpoint.TYPE_EARPIECE?2:type==CallEndpoint.TYPE_BLUETOOTH?1:0;
            if(score>priority){best=e;priority=score;}
        }
        if(best==null)return false;
        service.requestCallEndpointChange(best,service.getMainExecutor(),new OutcomeReceiver<Void,CallEndpointException>(){
            public void onResult(Void v){}
            public void onError(CallEndpointException e){service.routeFailure(token,loud);}
        });
        return true;
    }
}
