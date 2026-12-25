#version 150

in vec3 Position;

uniform mat4 ProjMat;
uniform mat4 ModelViewMat;

out vec2 vGuiPos;

void main() {
	vGuiPos = Position.xy;
	gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
}
