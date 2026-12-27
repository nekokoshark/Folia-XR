#pragma once
#include <openxr.h>
#include <cstdint>
namespace folia {
// Aggregate counts only. Never record poses, page contents or eye coordinates.
struct Audit {
    int strips=0,wall=0,frames=0,pairs=0,extra=0,errors=0,alpha=0,stereo=0,empty=0,missing=0;
    int64_t start=0;
    void submitted(XrResult result,const XrFrameEndInfo* f){
        if(result!=XR_SUCCESS||!f){errors++;strips=wall=0;return;}
        frames++;
        bool pair=false,transparent=false;
        for(uint32_t i=0;i<f->layerCount;i++){
            const auto* layer=f->layers[i];
            if(!layer||layer->type!=XR_TYPE_COMPOSITION_LAYER_PROJECTION)continue;
            const auto* projection=reinterpret_cast<const XrCompositionLayerProjection*>(layer);
            if(projection->viewCount!=2)continue;
            pair=true;
            if(f->environmentBlendMode==XR_ENVIRONMENT_BLEND_MODE_ALPHA_BLEND &&
               (layer->layerFlags&XR_COMPOSITION_LAYER_BLEND_TEXTURE_SOURCE_ALPHA_BIT))
                transparent=true;
        }
        stereo+=pair;alpha+=transparent;empty+=!f->layerCount;
        pairs+=pair&&wall==2;
        extra+=wall>0&&strips>2;
        missing+=wall>0&&wall!=2;
        strips=wall=0;
    }
};
}
