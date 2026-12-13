#version 450
layout(location=0) in vec3 position;
layout(location=1) in vec4 vertexColor;
layout(location=2) in vec2 vertexUV;
layout(location=0) out vec4 color;
layout(location=1) out vec2 uv;
void main(){gl_Position=vec4(position.xy*2.0-1.0,position.z,1.0);color=vertexColor;uv=vertexUV;}
