    function sampleShader(src,mode,name){
      const p=g.createProgram();
      function add(type,text){
        const s=g.createShader(type);g.shaderSource(s,text);g.compileShader(s);
        if(!g.getShaderParameter(s,g.COMPILE_STATUS))throw Error(g.getShaderInfoLog(s));
        g.attachShader(p,s);
      }
      add(g.VERTEX_SHADER,'#version 300 es\n out vec2 vUv;void main(){vUv=vec2((gl_VertexID<<1)&2,gl_VertexID&2);gl_Position=vec4(2.*vUv-1.,0.,1.);}');
      add(g.FRAGMENT_SHADER,src);g.linkProgram(p);
      if(!g.getProgramParameter(p,g.LINK_STATUS))throw Error(g.getProgramInfoLog(p));
      g.useProgram(p);g.viewport(0,0,32,32);
      const u=n=>g.getUniformLocation(p,n);
      g.uniform2f(u('uRes'),32,32);
      if(name==='meta'){
        g.uniform1f(u('uPixelRatio'),1);g.uniform1f(u('uDot'),2);
        g.uniform1f(u('uXRText'),mode);
      }else g.uniform1i(u('uXRPass'),mode);
      const tex=g.createTexture();g.bindTexture(g.TEXTURE_2D,tex);
      g.texParameteri(g.TEXTURE_2D,g.TEXTURE_MIN_FILTER,g.NEAREST);
      for(const mask of [0,255]){
        g.texImage2D(g.TEXTURE_2D,0,g.RGBA,1,1,0,g.RGBA,g.UNSIGNED_BYTE,new Uint8Array([mask,0,0,255]));
        g.drawArrays(g.TRIANGLES,0,3);
        const v=new Uint8Array(4);g.readPixels(16,16,1,1,g.RGBA,g.UNSIGNED_BYTE,v);
        const expected=mode===(name==='meta'?1:2)?mask:255;
        if(g.getError()||Math.abs(v[3]-expected)>1)throw Error(name+' '+mode+' mask='+mask+' rgba='+v);
      }
    }
    for(const m of [1,2])sampleShader(ne.programs('night','rain').main,m,'fog');
    for(const m of [0,1])sampleShader('#version 300 es\nprecision highp float;\n#define varying in\n#define texture2D texture\nout vec4 xrOutput;\n#define gl_FragColor xrOutput\n'+meta.develop,m,'meta');
