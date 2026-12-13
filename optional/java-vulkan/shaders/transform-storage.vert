#version 450
layout(std430,set=1,binding=0) readonly buffer Transform { mat4 mvp; };
layout(location=0) in vec3 position;
layout(location=1) in vec4 vertexColor;
layout(location=2) in vec2 vertexUV;
layout(location=0) out vec4 color;
layout(location=1) out vec2 uv;
void main(){gl_Position=mvp*vec4(position,1.0);color=vertexColor;uv=vertexUV;}
