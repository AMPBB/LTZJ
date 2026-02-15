package com.example.ltzj;

import android.content.Context;
import android.opengl.GLES30;
import android.opengl.GLSurfaceView;
import android.opengl.GLUtils;
import android.util.Log;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

public class GameSurfaceRender implements GLSurfaceView.Renderer{
    private String log_tag="GameSurfaceRender";
    private Context gamesurface_context=null;
    private int background_texture_id=-1;
    private float uv_offsetx=0.0f;
    private float uv_offsety=1.0f;
    private float scroll_speed_x=0.002f;
    private float scroll_speed_y=0.001f;
    private int program_id=-1;
    private int vbo_id=-1;
    private int uv_offset_location=-1;

    private static final float RED = 0.2f;
    private static final float GREEN = 0.6f;
    private static final float BLUE = 1.0f;
    private static final float ALPHA = 1.0f;
    private boolean first_drawed=false;

    private int mTexWidth;
    private int mTexHeight;
    private int mScreenWidth;
    private int mScreenHeight;
    private FloatBuffer mAdaptedVertexBuffer;

    public GameSurfaceRender(Context parent) {
        gamesurface_context = parent;
    }

    @Override
    public void onSurfaceCreated(GL10 gl10, EGLConfig eglConfig) {
        GLES30.glClearColor(RED, GREEN, BLUE, ALPHA);
        GLES30.glEnable(GLES30.GL_TEXTURE_2D);
        GLES30.glEnable(GLES30.GL_DEPTH_TEST);
        GLES30.glDepthFunc(GLES30.GL_LESS);

        background_texture_id=createTextureFromMipmap(R.mipmap.background_1);

        if (background_texture_id == -1) {
            Log.e(log_tag, "纹理加载失败！");
            return;
        }

        // 3. 编译并链接着色器程序
        program_id = createProgram(VERTEX_SHADER_CODE, FRAGMENT_SHADER_CODE);
        if (program_id == -1) {
            Log.e(log_tag, "着色器程序创建失败！");
            return;
        }

        // 4. 获取着色器统一变量位置（uUvOffset：UV偏移量）
        uv_offset_location = GLES30.glGetUniformLocation(program_id, "uUvOffset");
        if (uv_offset_location == -1) {
            Log.e(log_tag, "获取uUvOffset变量位置失败！");
        }

        // 5. 创建并初始化顶点缓冲VBO（全屏矩形：位置+UV坐标）
        initFullScreenVBO();
    }

    @Override
    public void onSurfaceChanged(GL10 gl10, int width, int height) {
        mScreenWidth = width;
        mScreenHeight = height;
        GLES30.glViewport(0, 0, width, height);
        calculateAdaptedVertex();
        Log.i(log_tag,"mScreenWidth="+mScreenWidth+",mScreenHeight="+mScreenHeight);
    }

    // ====================== 第四步：逐帧渲染+滚动更新（onDrawFrame，核心） ======================
    @Override
    public void onDrawFrame(GL10 gl10) {
//        if(first_drawed) return;
        // 1. 清屏：清空颜色和深度缓冲区
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT | GLES30.GL_DEPTH_BUFFER_BIT);

        // 2. 检查核心资源是否有效（纹理/着色器/VBO）
        if (background_texture_id == -1 || program_id == -1 || vbo_id == -1) {
            return;
        }

        uv_offsety -= scroll_speed_y;
        uv_offsety = (uv_offsety+1.0f) % 1.0f;
//        Log.i(log_tag, "UV偏移量：x=" + uv_offsetx + ", y=" + uv_offsety);

        // 4. 使用着色器程序
        GLES30.glUseProgram(program_id);
        if (uv_offset_location != -1) {
            GLES30.glUniform2f(uv_offset_location, uv_offsetx, uv_offsety);
        } else {
            Log.e(log_tag, "uUvOffset变量位置获取失败，无法传递偏移量");
        }

        // 5. 传递UV偏移量给着色器的统一变量uUvOffset
        GLES30.glUniform2f(uv_offset_location, uv_offsetx, uv_offsety);

        // 6. 绑定纹理：将加载的背景纹理绑定到纹理单元0
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, background_texture_id);
        // 将纹理单元0赋值给采样器uTexture（默认0，可省略，此处为规范）
        GLES30.glUniform1i(GLES30.glGetUniformLocation(program_id, "uTexture"), 0);

        // ========== 核心修改：使用适配后的顶点缓冲区绘制 ==========
        // 重置缓冲区指针到起始位置
        mAdaptedVertexBuffer.position(0);
        // 配置0号属性：顶点位置（location=0）
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 4 * Float.BYTES, mAdaptedVertexBuffer);
        GLES30.glEnableVertexAttribArray(0);
        // 配置1号属性：UV坐标（location=1），缓冲区指针偏移2个float（8字节）
        mAdaptedVertexBuffer.position(2);
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, 4 * Float.BYTES, mAdaptedVertexBuffer);
        GLES30.glEnableVertexAttribArray(1);
        // =======================================================

        // 8. 绘制：三角形带（4个顶点绘制2个三角形，组成全屏矩形）
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4);

//        try {
//            Thread.sleep(1000);
//        } catch (InterruptedException e) {
//            throw new RuntimeException(e);
//        }

        // 9. 解绑资源（避免后续冲突，规范操作）
        GLES30.glDisableVertexAttribArray(0);
        GLES30.glDisableVertexAttribArray(1);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0);
        GLES30.glUseProgram(0);
        first_drawed=true;
    }

    // ====================== 工具方法1：从Mipmap加载图片并创建OpenGL纹理 ======================
    private int createTextureFromMipmap(int resId) {
        // 1. 生成纹理ID（OpenGL中申请唯一标识）
        int[] textureIds = new int[1];
        GLES30.glGenTextures(1, textureIds, 0);
        int textureId = textureIds[0];
        if (textureId == 0) {
            Log.e(log_tag, "生成纹理ID失败！");
            return -1;
        }

        // 2. 绑定纹理（操作纹理前必须先绑定）
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textureId);

        // 3. 设置纹理参数（核心：REPEAT重复模式，实现无限滚动）
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_REPEAT);
        // 纹理缩小过滤：GL_LINEAR 平滑缩放（避免锯齿）
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR);
        // 纹理放大过滤：GL_LINEAR 平滑缩放
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR);

        // 4. 从Mipmap加载Bitmap并关联到OpenGL纹理
        Bitmap bitmap = BitmapFactory.decodeResource(gamesurface_context.getResources(), resId);
        if (bitmap == null) {
            Log.e(log_tag, "加载mipmap图片失败：resId=" + resId);
            GLES30.glDeleteTextures(1, textureIds, 0); // 释放无效纹理ID
            return -1;
        }
        mTexWidth = bitmap.getWidth();
        mTexHeight = bitmap.getHeight();
        // 将Bitmap像素数据写入OpenGL纹理
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bitmap, 0);
        bitmap.recycle(); // 回收Bitmap，避免内存泄漏

        // 5. 解绑纹理
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0);

        return textureId;
    }

    /**
     * 计算适配长宽比的顶点坐标（核心）
     * 原则：垂直方向满屏（-1~1），水平方向按纹理比例缩放，居中显示，左右裁剪
     */
    private void calculateAdaptedVertex() {
        // 安全判断：宽高未初始化则跳过
        if (mTexWidth == 0 || mTexHeight == 0 || mScreenWidth == 0 || mScreenHeight == 0) {
            Log.w(log_tag, "宽高未初始化，跳过顶点适配");
            return;
        }

        // 核心：计算【统一缩放因子】- 按水平方向满屏计算（你需要的240→1080）
        // 缩放因子 = 屏幕宽度 / 纹理宽度 → 1080/240 = 4.5f，水平垂直同步放大，保证长宽比
        float scale = (float) mScreenWidth / mTexWidth ;
        float scale_screen=(float)mScreenHeight/mScreenWidth;
        Log.i(log_tag, "统一缩放因子：" + scale);

        // 生成适配后的顶点数据：
        // 位置坐标：按缩放因子放大，水平方向[-1,1]（满屏1080），垂直方向[-scale*h/w, scale*h/w]（按比例放大至9000）
        // UV坐标：完全不变（0~1），保证滚动逻辑不受影响
        float[] adaptedVertexData = {
                // 位置（x,y）                UV坐标（u,v）→ 完全不变，保留滚动核心
                -1.0f,  scale * scale_screen,   0.0f, 0.0f, // 左上
                -1.0f, -scale * scale_screen,   0.0f, 1.0f, // 左下
                1.0f,   scale * scale_screen,   1.0f, 0.0f, // 右上
                1.0f,  -scale * scale_screen,   1.0f, 1.0f  // 右下
        };

        // 转换为OpenGL要求的直接FloatBuffer（和之前格式一致，无需修改）
        ByteBuffer byteBuffer = ByteBuffer.allocateDirect(adaptedVertexData.length * Float.BYTES);
        byteBuffer.order(ByteOrder.nativeOrder());
        mAdaptedVertexBuffer = byteBuffer.asFloatBuffer();
        mAdaptedVertexBuffer.put(adaptedVertexData);
        mAdaptedVertexBuffer.position(0);
        Log.i(log_tag, "顶点适配完成，垂直放大后高度（NDC）：" + 2 * scale * ((float)mTexHeight/mTexWidth));
    }

    // ====================== 工具方法2：初始化全屏矩形VBO（位置+UV坐标） ======================
    private void initFullScreenVBO() {
        // 全屏矩形顶点数据：归一化设备坐标（NDC），范围[-1,1]，覆盖整个屏幕
        // 每个顶点包含：2个位置坐标（x,y） + 2个UV坐标（u,v），共4个float
        // GL_TRIANGLE_STRIP模式：4个顶点绘制2个三角形，组成矩形
        float[] vertexData = {
                // 位置          UV坐标
                -1.0f,  1.0f,   0.0f, 0.0f, // 左上
                -1.0f, -1.0f,   0.0f, 1.0f, // 左下
                1.0f,  1.0f,   1.0f, 0.0f, // 右上
                1.0f, -1.0f,   1.0f, 1.0f  // 右下
        };

        // 1. 生成VBO ID
        int[] vboIds = new int[1];
        GLES30.glGenBuffers(1, vboIds, 0);
        vbo_id = vboIds[0];
        if (vbo_id == 0) {
            Log.e(log_tag, "生成VBO ID失败！");
            return;
        }

        // 2. 创建【直接FloatBuffer】（关键修复：OpenGL ES要求直接缓冲区）
        // 步骤：先分配字节缓冲区 → 设为原生字节序 → 转换为FloatBuffer
        ByteBuffer byteBuffer = ByteBuffer.allocateDirect(vertexData.length * Float.BYTES);
        byteBuffer.order(ByteOrder.nativeOrder()); // 必须与设备原生字节序一致
        FloatBuffer vertexBuffer = byteBuffer.asFloatBuffer();
        vertexBuffer.put(vertexData); // 将顶点数据写入缓冲区
        vertexBuffer.position(0); // 重置缓冲区指针到起始位置

        // 3. 绑定VBO并写入数据（修正数据大小计算：用Float.BYTES而非Float.SIZE）
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo_id);
        GLES30.glBufferData(
                GLES30.GL_ARRAY_BUFFER,
                vertexData.length * Float.BYTES, // 正确：字节数 = 数组长度 × 单个Float字节数
                vertexBuffer, // 直接缓冲区，非空
                GLES30.GL_STATIC_DRAW // 静态数据（仅写入一次，多次读取）
        );

        // 4. 解绑VBO
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0);
    }

    // ====================== 工具方法3：编译着色器+链接程序 ======================
    private int createProgram(String vertexShaderCode, String fragmentShaderCode) {
        // 1. 编译顶点着色器
        int vertexShader = compileShader(GLES30.GL_VERTEX_SHADER, vertexShaderCode);
        if (vertexShader == -1) return -1;

        // 2. 编译片元着色器
        int fragmentShader = compileShader(GLES30.GL_FRAGMENT_SHADER, fragmentShaderCode);
        if (fragmentShader == -1) {
            GLES30.glDeleteShader(vertexShader); // 编译失败，释放顶点着色器
            return -1;
        }

        // 3. 创建并链接程序
        int program = GLES30.glCreateProgram();
        if (program == 0) {
            Log.e(log_tag, "创建着色器程序失败！");
            return -1;
        }
        GLES30.glAttachShader(program, vertexShader); // 附加顶点着色器
        GLES30.glAttachShader(program, fragmentShader); // 附加片元着色器
        GLES30.glLinkProgram(program); // 链接程序

        // 4. 检查链接结果
        int[] linkStatus = new int[1];
        GLES30.glGetProgramiv(program, GLES30.GL_LINK_STATUS, linkStatus, 0);
        if (linkStatus[0] != GLES30.GL_TRUE) {
            Log.e(log_tag, "着色器程序链接失败：" + GLES30.glGetProgramInfoLog(program));
            GLES30.glDeleteProgram(program);
            GLES30.glDeleteShader(vertexShader);
            GLES30.glDeleteShader(fragmentShader);
            return -1;
        }

        // 5. 释放着色器（链接后程序已包含着色器代码，可释放）
        GLES30.glDeleteShader(vertexShader);
        GLES30.glDeleteShader(fragmentShader);

        return program;
    }

    // 编译单个着色器
    private int compileShader(int type, String shaderCode) {
        int shader = GLES30.glCreateShader(type);
        if (shader == 0) {
            Log.e(log_tag, "创建着色器失败：type=" + type);
            return -1;
        }
        GLES30.glShaderSource(shader, shaderCode);
        GLES30.glCompileShader(shader);

        // 检查编译结果
        int[] compileStatus = new int[1];
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, compileStatus, 0);
        if (compileStatus[0] != GLES30.GL_TRUE) {
            Log.e(log_tag, "着色器编译失败：" + GLES30.glGetShaderInfoLog(shader));
            GLES30.glDeleteShader(shader);
            return -1;
        }
        return shader;
    }

    // ====================== 资源释放：避免内存泄漏 ======================
    public void releaseResources() {
        // 删除纹理
        if (background_texture_id != -1) {
            GLES30.glDeleteTextures(1, new int[]{background_texture_id}, 0);
            background_texture_id = -1;
        }
        // 删除VBO
        if (vbo_id != -1) {
            GLES30.glDeleteBuffers(1, new int[]{vbo_id}, 0);
            vbo_id = -1;
        }
        // 删除着色器程序
        if (program_id != -1) {
            GLES30.glDeleteProgram(program_id);
            program_id = -1;
        }
    }



    private static final String VERTEX_SHADER_CODE =
            "#version 300 es\n" + // OpenGL ES 3.* 必须声明版本
                    "layout (location = 0) in vec2 aPos; // 顶点位置（归一化设备坐标）\n" +
                    "layout (location = 1) in vec2 aTexCoord; // 原始纹理UV坐标\n" +
                    "out vec2 vTexCoord; // 传递给片元着色器的UV坐标\n" +
                    "void main() {\n" +
                    "    gl_Position = vec4(aPos, 0.0, 1.0); // 齐次坐标，z=0（2D）,w=1\n" +
                    "    vTexCoord = aTexCoord; // 直接传递原始UV坐标\n" +
                    "}";
    private static final String FRAGMENT_SHADER_CODE =
            "#version 300 es\n" +
                    "precision mediump float; // 精度限定符（ES3.* 必须声明）\n" +
                    "in vec2 vTexCoord; // 接收顶点着色器的UV坐标\n" +
                    "out vec4 fragColor; // 输出像素颜色\n" +
                    "uniform sampler2D uTexture; // 纹理采样器（绑定纹理ID）\n" +
                    "uniform vec2 uUvOffset; // 外部传递的UV偏移量\n" +
                    "void main() {\n" +
                    "    // 核心：计算偏移后的UV坐标，mod取余保证纹理重复（避免偏移量无限增大）\n" +
                    "    vec2 offsetTexCoord = mod(vTexCoord + uUvOffset, 1.0);\n" +
                    "    // 采样纹理：根据偏移后的UV坐标获取像素颜色\n" +
                    "    fragColor = texture(uTexture, offsetTexCoord);\n" +
                    "}";
}
