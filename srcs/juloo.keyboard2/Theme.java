package juloo.keyboard2;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.util.AttributeSet;

public final class Theme
{
  // Key colors
  public final int colorKeyboard;
  public final int colorKey;
  public final int colorKeyActivated;
  public final int colorKeyAction;
  public final int colorKeySpaceBar;
  public final int colorKeyFunction;

  // Optional keyboard background gradient (upstream)
  public final boolean hasKeyboardGradient;
  public final int keyboardGradientStart;
  public final int keyboardGradientEnd;

  // Label colors
  public final int lockedColor;
  public final int activatedColor;
  public final int pressedColor;
  public final int labelColor;
  public final int subLabelColor;
  public final int secondaryLabelColor;
  public final int greyedLabelColor;
  public final int actionLabelColor;
  public final int actionSubLabelColor;
  public final int actionSecondaryLabelColor;
  public final int actionGreyedLabelColor;
  public final int functionLabelColor;
  public final int functionSubLabelColor;
  public final int functionSecondaryLabelColor;
  public final int functionGreyedLabelColor;

  // Keycap vertical shading & indicator strip (Termux Launcher)
  public final int[] indicatorColors;
  public final int keyGradientTopOverlay;
  public final int keyGradientBottomOverlay;

  // Key borders
  public final float keyBorderRadius;
  public final float keyBorderWidth;
  public final float keyBorderWidthActivated;
  public final float keyBorderWidthAction;
  public final float keyBorderWidthSpaceBar;
  public final int keyBorderColorLeft;
  public final int keyBorderColorTop;
  public final int keyBorderColorRight;
  public final int keyBorderColorBottom;
  public final float opacity;

  // System IME navigation bar (upstream)
  public final int colorNavBar;
  public final boolean isLightNavBar;

  public Theme(Context context, Palette palette)
  {
    getKeyFont(context);
    hasKeyboardGradient = false;
    keyboardGradientStart = 0;
    keyboardGradientEnd = 0;
    colorNavBar = palette.keyboardBackground;
    isLightNavBar = false;

    colorKeyboard = palette.keyboardBackground;
    colorKey = palette.keyBackground;
    colorKeyActivated = palette.activatedKeyBackground;
    colorKeyAction = palette.actionKeyBackground;
    colorKeySpaceBar = palette.spaceBarBackground;
    colorKeyFunction = palette.functionKeyBackground;
    labelColor = palette.labelColor;
    subLabelColor = palette.subLabelColor;
    secondaryLabelColor = adjustLight(palette.labelColor, palette.secondaryDimming);
    greyedLabelColor = adjustLight(palette.labelColor, palette.greyedDimming);
    actionLabelColor = palette.actionLabelColor;
    actionSubLabelColor = palette.actionSubLabelColor;
    actionSecondaryLabelColor = adjustLight(palette.actionLabelColor, palette.secondaryDimming);
    actionGreyedLabelColor = adjustLight(palette.actionLabelColor, palette.greyedDimming);
    functionLabelColor = palette.functionLabelColor;
    functionSubLabelColor = palette.functionLabelColor;
    functionSecondaryLabelColor = adjustLight(palette.functionLabelColor, palette.secondaryDimming);
    functionGreyedLabelColor = adjustLight(palette.functionLabelColor, palette.greyedDimming);
    indicatorColors = palette.indicatorColors;
    keyGradientTopOverlay = palette.keyGradientTopOverlay;
    keyGradientBottomOverlay = palette.keyGradientBottomOverlay;
    activatedColor = palette.activatedLabelColor;
    pressedColor = palette.pressedLabelColor;
    lockedColor = palette.lockedModifierColor;
    keyBorderRadius = palette.borderRadius;
    keyBorderWidth = palette.borderEnabled ? palette.borderWidth : 0f;
    keyBorderWidthActivated = keyBorderWidth;
    keyBorderWidthAction = keyBorderWidth;
    keyBorderWidthSpaceBar = keyBorderWidth;
    keyBorderColorLeft = palette.borderColor;
    keyBorderColorTop = palette.borderColor;
    keyBorderColorRight = palette.borderColor;
    keyBorderColorBottom = palette.borderColor;
    opacity = palette.opacity;
  }

  public Theme(Context context, AttributeSet attrs)
  {
    getKeyFont(context);
    TypedArray s = context.getTheme().obtainStyledAttributes(attrs, R.styleable.keyboard, 0, 0);
    hasKeyboardGradient = s.hasValue(R.styleable.keyboard_keyboardGradientStart)
        && s.hasValue(R.styleable.keyboard_keyboardGradientEnd);
    keyboardGradientStart = s.getColor(R.styleable.keyboard_keyboardGradientStart, 0);
    keyboardGradientEnd = s.getColor(R.styleable.keyboard_keyboardGradientEnd, 0);
    colorKeyboard = s.getColor(R.styleable.keyboard_colorKeyboard, 0xFF1B1B1B);
    colorKey = s.getColor(R.styleable.keyboard_colorKey, 0);
    colorKeyActivated = s.getColor(R.styleable.keyboard_colorKeyActivated, 0);
    colorKeyAction = s.getColor(R.styleable.keyboard_colorKeyAction, colorKey);
    colorKeySpaceBar = s.getColor(R.styleable.keyboard_colorKeySpaceBar, colorKey);
    colorKeyFunction = colorKeyAction;
    colorNavBar = s.getColor(R.styleable.keyboard_navigationBarColor, 0);
    isLightNavBar = s.getBoolean(R.styleable.keyboard_windowLightNavigationBar, false);

    labelColor = s.getColor(R.styleable.keyboard_colorLabel, 0);
    activatedColor = s.getColor(R.styleable.keyboard_colorLabelActivated, 0);
    pressedColor = s.getColor(R.styleable.keyboard_colorLabelPressed, labelColor);
    lockedColor = s.getColor(R.styleable.keyboard_colorLabelLocked, 0);
    subLabelColor = s.getColor(R.styleable.keyboard_colorSubLabel, 0);
    float secDim = s.getFloat(R.styleable.keyboard_secondaryDimming, 0.25f);
    float greyDim = s.getFloat(R.styleable.keyboard_greyedDimming, 0.5f);
    secondaryLabelColor = adjustLight(labelColor, secDim);
    greyedLabelColor = adjustLight(labelColor, greyDim);

    actionLabelColor = labelColor;
    actionSubLabelColor = subLabelColor;
    actionSecondaryLabelColor = secondaryLabelColor;
    actionGreyedLabelColor = greyedLabelColor;
    functionLabelColor = labelColor;
    functionSubLabelColor = subLabelColor;
    functionSecondaryLabelColor = secondaryLabelColor;
    functionGreyedLabelColor = greyedLabelColor;

    // Subtle top-to-bottom glass sheen matching Termux Launcher's keycap gradient
    indicatorColors = null;
    keyGradientTopOverlay = 0x14FFFFFF;
    keyGradientBottomOverlay = 0x10000000;
    opacity = 1.0f;

    keyBorderRadius = s.getDimension(R.styleable.keyboard_keyBorderRadius, 0);
    keyBorderWidth = s.getDimension(R.styleable.keyboard_keyBorderWidth, 0);
    keyBorderWidthActivated = s.getDimension(R.styleable.keyboard_keyBorderWidthActivated, 0);
    keyBorderWidthAction = s.getDimension(R.styleable.keyboard_keyBorderWidthAction, 0);
    keyBorderWidthSpaceBar = s.getDimension(R.styleable.keyboard_keyBorderWidthSpaceBar, 0);
    keyBorderColorLeft = s.getColor(R.styleable.keyboard_keyBorderColorLeft, colorKey);
    keyBorderColorTop = s.getColor(R.styleable.keyboard_keyBorderColorTop, colorKey);
    keyBorderColorRight = s.getColor(R.styleable.keyboard_keyBorderColorRight, colorKey);
    keyBorderColorBottom = s.getColor(R.styleable.keyboard_keyBorderColorBottom, colorKey);
    s.recycle();
  }

  /** Interpolate the 'value' component toward its opposite by 'alpha'. */
  static int adjustLight(int color, float alpha)
  {
    float[] hsv = new float[3];
    Color.colorToHSV(color, hsv);
    float v = hsv[2];
    hsv[2] = alpha - (2 * alpha - 1) * v;
    return Color.HSVToColor(Color.alpha(color), hsv);
  }

  static int multiplyAlpha(int alpha, float opacity)
  {
    return Math.max(0, Math.min(255, Math.round(alpha * opacity)));
  }

  Paint initIndicationPaint(Paint.Align align, Typeface font)
  {
    Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    paint.setTextAlign(align);
    if (font != null)
      paint.setTypeface(font);
    return paint;
  }

  static Typeface _key_font = null;

  public static synchronized Typeface getKeyFont(Context context)
  {
    if (_key_font == null)
      _key_font = Typeface.createFromAsset(context.getAssets(), "special_font.ttf");
    return _key_font;
  }

  public static final class Palette
  {
    public final int keyboardBackground;
    public final int keyBackground;
    public final int actionKeyBackground;
    public final int spaceBarBackground;
    public final int activatedKeyBackground;
    public final int labelColor;
    public final int subLabelColor;
    public final int activatedLabelColor;
    public final int pressedLabelColor;
    public final int lockedModifierColor;
    public final int borderColor;
    public final boolean borderEnabled;
    public final float borderWidth;
    public final float borderRadius;
    public final float opacity;
    public final float secondaryDimming;
    public final float greyedDimming;
    public final int actionLabelColor;
    public final int actionSubLabelColor;
    public final int[] indicatorColors;
    public final int keyGradientTopOverlay;
    public final int keyGradientBottomOverlay;
    public final int functionKeyBackground;
    public final int functionLabelColor;

    public Palette(int keyboardBackground, int keyBackground,
        int actionKeyBackground, int spaceBarBackground,
        int activatedKeyBackground, int labelColor, int subLabelColor,
        int activatedLabelColor, int pressedLabelColor,
        int lockedModifierColor, int borderColor, boolean borderEnabled,
        float borderWidth, float borderRadius, float opacity,
        float secondaryDimming, float greyedDimming,
        int actionLabelColor, int actionSubLabelColor, int[] indicatorColors,
        int keyGradientTopOverlay, int keyGradientBottomOverlay,
        int functionKeyBackground, int functionLabelColor)
    {
      this.keyboardBackground = keyboardBackground;
      this.keyBackground = keyBackground;
      this.actionKeyBackground = actionKeyBackground;
      this.spaceBarBackground = spaceBarBackground;
      this.activatedKeyBackground = activatedKeyBackground;
      this.labelColor = labelColor;
      this.subLabelColor = subLabelColor;
      this.activatedLabelColor = activatedLabelColor;
      this.pressedLabelColor = pressedLabelColor;
      this.lockedModifierColor = lockedModifierColor;
      this.borderColor = borderColor;
      this.borderEnabled = borderEnabled;
      this.borderWidth = borderWidth;
      this.borderRadius = borderRadius;
      this.opacity = opacity;
      this.secondaryDimming = secondaryDimming;
      this.greyedDimming = greyedDimming;
      this.actionLabelColor = actionLabelColor;
      this.actionSubLabelColor = actionSubLabelColor;
      this.indicatorColors = indicatorColors == null ? null : indicatorColors.clone();
      this.keyGradientTopOverlay = keyGradientTopOverlay;
      this.keyGradientBottomOverlay = keyGradientBottomOverlay;
      this.functionKeyBackground = functionKeyBackground;
      this.functionLabelColor = functionLabelColor;
    }
  }

  public static final class Computed
  {
    public final float vertical_margin;
    public final float horizontal_margin;
    public final float margin_top;
    public final float margin_left;
    public final float row_height;
    public final Paint keyboard_background_paint;
    public final Paint indication_paint;

    public final Key key;
    public final Key key_activated;
    public final Key key_action;
    public final Key key_function;
    public final Key key_space_bar;
    public final Key key_suggestion;

    public Computed(Theme theme, Config config, float keyWidth, KeyboardData layout)
    {
      this(theme, config, keyWidth, layout,
          Math.min(config.keyboard_rows_height_pixels,
              (config.screenHeightPixels - config.keyboard_rows_height_pixels) / layout.keysHeight),
          1f, -1f, -1f);
    }

    public Computed(Theme theme, Config config, float keyWidth,
        KeyboardData layout, float rowHeight, float keyMarginScale,
        float keyCornerRadiusOverridePx, float keyOpacityOverride)
    {
      row_height = rowHeight;
      vertical_margin = config.key_vertical_margin * keyMarginScale * row_height;
      horizontal_margin = config.key_horizontal_margin * keyMarginScale * keyWidth;
      margin_top = config.marginTop + vertical_margin / 2f;
      margin_left = horizontal_margin / 2f;
      keyboard_background_paint = init_keyboard_background_paint(theme,
          margin_top + row_height * layout.keysHeight + config.margin_bottom);
      key = new Key(theme, config, keyWidth, false, KeyboardData.Key.Role.Normal,
          keyCornerRadiusOverridePx, keyOpacityOverride, false);
      key_action = new Key(theme, config, keyWidth, false, KeyboardData.Key.Role.Action,
          keyCornerRadiusOverridePx, keyOpacityOverride, false);
      key_function = new Key(theme, config, keyWidth, false, KeyboardData.Key.Role.Action,
          keyCornerRadiusOverridePx, keyOpacityOverride, true);
      key_space_bar = new Key(theme, config, keyWidth, false, KeyboardData.Key.Role.Space_bar,
          keyCornerRadiusOverridePx, keyOpacityOverride, false);
      key_activated = new Key(theme, config, keyWidth, true, KeyboardData.Key.Role.Normal,
          keyCornerRadiusOverridePx, keyOpacityOverride, false);
      key_suggestion = new Key(theme, config, keyWidth, false, KeyboardData.Key.Role.Suggestion,
          keyCornerRadiusOverridePx, keyOpacityOverride, false);
      indication_paint = init_label_paint(config.labelFont);
      indication_paint.setColor(theme.subLabelColor);
    }

    static Paint init_keyboard_background_paint(Theme theme, float height)
    {
      if (!theme.hasKeyboardGradient)
        return null;
      Paint p = new Paint();
      p.setShader(new LinearGradient(
          0, 0, 0, height,
          theme.keyboardGradientStart,
          theme.keyboardGradientEnd,
          Shader.TileMode.CLAMP));
      return p;
    }

    public static final class Key
    {
      public final Paint bg_paint = new Paint(Paint.ANTI_ALIAS_FLAG);
      public final boolean border_uniform;
      final LinearGradient _bg_gradient;
      private final Matrix _bg_gradient_matrix;
      public final Paint border_left_paint;
      public final Paint border_top_paint;
      public final Paint border_right_paint;
      public final Paint border_bottom_paint;
      public final float border_width;
      public final float border_radius;
      public final int labelColor;
      public final int subLabelColor;
      public final int secondaryLabelColor;
      public final int greyedLabelColor;
      final Paint _label_paint;
      final Paint _special_label_paint;
      final Paint _sublabel_paint;
      final Paint _special_sublabel_paint;
      final Paint _symbol_label_paint;
      final Paint _symbol_sublabel_paint;
      final int _label_alpha_bits;
      private final int _fill;
      private final int _grad_top;
      private final int _grad_bottom;
      private final Matrix _override_gradient_matrix = new Matrix();
      private int _override_gradient_color;
      private LinearGradient _override_gradient;

      public int fillAlpha() { return Color.alpha(_fill); }

      public Key(Theme theme, Config config, float keyWidth, boolean activated,
          KeyboardData.Key.Role role, float keyCornerRadiusOverridePx,
          float keyOpacityOverride, boolean functionStyle)
      {
        border_radius = keyCornerRadiusOverridePx >= 0f
            ? keyCornerRadiusOverridePx
            : (config.borderConfig ? config.customBorderRadius * keyWidth : theme.keyBorderRadius);
        int bg_color;
        int alpha;
        if (activated)
        {
          bg_color = theme.colorKeyActivated;
          border_width = config.borderConfig ? config.customBorderLineWidth : theme.keyBorderWidthActivated;
          alpha = config.keyActivatedOpacity;
        }
        else
        {
          switch (role)
          {
            case Action:
              bg_color = functionStyle ? theme.colorKeyFunction : theme.colorKeyAction;
              border_width = config.borderConfig ? config.customBorderLineWidth : theme.keyBorderWidthAction;
              break;
            case Space_bar:
              bg_color = theme.colorKeySpaceBar;
              border_width = config.borderConfig ? config.customBorderLineWidth : theme.keyBorderWidthSpaceBar;
              break;
            case Suggestion:
              bg_color = Color.TRANSPARENT;
              border_width = 0f;
              break;
            default:
              bg_color = theme.colorKey;
              border_width = config.borderConfig ? config.customBorderLineWidth : theme.keyBorderWidth;
              break;
          }
          alpha = config.keyOpacity;
        }

        boolean actionRole = role == KeyboardData.Key.Role.Action && !functionStyle;
        if (functionStyle)
        {
          labelColor = theme.functionLabelColor;
          subLabelColor = theme.functionSubLabelColor;
          secondaryLabelColor = theme.functionSecondaryLabelColor;
          greyedLabelColor = theme.functionGreyedLabelColor;
        }
        else if (actionRole)
        {
          labelColor = theme.actionLabelColor;
          subLabelColor = theme.actionSubLabelColor;
          secondaryLabelColor = theme.actionSecondaryLabelColor;
          greyedLabelColor = theme.actionGreyedLabelColor;
        }
        else
        {
          labelColor = theme.labelColor;
          subLabelColor = theme.subLabelColor;
          secondaryLabelColor = theme.secondaryLabelColor;
          greyedLabelColor = theme.greyedLabelColor;
        }

        int fill;
        if (keyOpacityOverride >= 0f && !activated && Color.alpha(bg_color) != 0)
          fill = Color.argb(Math.round(255f * Math.min(1f, keyOpacityOverride)),
              Color.red(bg_color), Color.green(bg_color), Color.blue(bg_color));
        else
          fill = withAlpha(bg_color, alpha, theme.opacity);
        _fill = fill;
        _grad_top = theme.keyGradientTopOverlay;
        _grad_bottom = theme.keyGradientBottomOverlay;
        bg_paint.setColor(fill);
        if ((theme.keyGradientTopOverlay != 0 || theme.keyGradientBottomOverlay != 0)
            && Color.alpha(fill) > 0)
        {
          _bg_gradient = new LinearGradient(0f, 0f, 0f, 1f,
              compositeOver(theme.keyGradientTopOverlay, fill),
              compositeOver(theme.keyGradientBottomOverlay, fill),
              Shader.TileMode.CLAMP);
          _bg_gradient_matrix = new Matrix();
          bg_paint.setShader(_bg_gradient);
        }
        else
        {
          _bg_gradient = null;
          _bg_gradient_matrix = null;
        }

        border_uniform = theme.keyBorderColorLeft == theme.keyBorderColorTop
            && theme.keyBorderColorLeft == theme.keyBorderColorRight
            && theme.keyBorderColorLeft == theme.keyBorderColorBottom;
        border_left_paint = init_border_paint(theme, config.keyOpacity, border_width, theme.keyBorderColorLeft);
        border_top_paint = init_border_paint(theme, config.keyOpacity, border_width, theme.keyBorderColorTop);
        border_right_paint = init_border_paint(theme, config.keyOpacity, border_width, theme.keyBorderColorRight);
        border_bottom_paint = init_border_paint(theme, config.keyOpacity, border_width, theme.keyBorderColorBottom);

        _label_paint = init_label_paint(config.labelFont);
        _special_label_paint = init_label_paint(_key_font);
        _sublabel_paint = init_label_paint(config.labelFont);
        _special_sublabel_paint = init_label_paint(_key_font);
        Typeface symbolFont = config.symbolFont != null ? config.symbolFont : config.labelFont;
        _symbol_label_paint = init_label_paint(symbolFont);
        _symbol_sublabel_paint = init_label_paint(symbolFont);
        _label_alpha_bits = (config.labelBrightness & 0xFF) << 24;
      }

      public void positionGradient(float y, float keyH)
      {
        if (_bg_gradient == null)
          return;
        _bg_gradient_matrix.setScale(1f, Math.max(1f, keyH));
        _bg_gradient_matrix.postTranslate(0f, y);
        _bg_gradient.setLocalMatrix(_bg_gradient_matrix);
      }

      public void applyOverrideFill(Paint paint, int overrideColor, float y, float keyH)
      {
        int fill = Color.argb(Color.alpha(_fill), Color.red(overrideColor),
            Color.green(overrideColor), Color.blue(overrideColor));
        paint.setColor(fill);
        if ((_grad_top != 0 || _grad_bottom != 0) && Color.alpha(fill) > 0)
        {
          if (_override_gradient == null || _override_gradient_color != overrideColor)
          {
            _override_gradient_color = overrideColor;
            _override_gradient = new LinearGradient(0f, 0f, 0f, 1f,
                compositeOver(_grad_top, fill), compositeOver(_grad_bottom, fill),
                Shader.TileMode.CLAMP);
          }
          _override_gradient_matrix.setScale(1f, Math.max(1f, keyH));
          _override_gradient_matrix.postTranslate(0f, y);
          _override_gradient.setLocalMatrix(_override_gradient_matrix);
          paint.setShader(_override_gradient);
        }
        else
          paint.setShader(null);
      }

      public Paint label_paint(boolean special_font, CharSequence label, int color, float text_size)
      {
        Paint p = pick(LabelFace.of(special_font, label), _special_label_paint,
            _symbol_label_paint, _label_paint);
        p.setColor((color & 0x00FFFFFF) | _label_alpha_bits);
        p.setTextSize(text_size);
        return p;
      }

      public Paint label_paint(boolean special_font, int color, float text_size)
      {
        return label_paint(special_font, "", color, text_size);
      }

      private static Paint pick(LabelFace face, Paint key, Paint symbol, Paint text)
      {
        switch (face)
        {
          case KEY: return key;
          case SYMBOL: return symbol;
          default: return text;
        }
      }

      public Paint sublabel_paint(boolean special_font, CharSequence label, int color,
          float text_size, Paint.Align align)
      {
        Paint p = pick(LabelFace.of(special_font, label), _special_sublabel_paint,
            _symbol_sublabel_paint, _sublabel_paint);
        p.setColor((color & 0x00FFFFFF) | _label_alpha_bits);
        p.setTextSize(text_size);
        p.setTextAlign(align);
        return p;
      }

      public Paint sublabel_paint(boolean special_font, int color, float text_size, Paint.Align align)
      {
        return sublabel_paint(special_font, "", color, text_size, align);
      }
    }

    static Paint init_border_paint(Theme theme, int alpha, float width, int color)
    {
      Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(width);
      p.setColor(withAlpha(color, alpha, theme.opacity));
      return p;
    }

    static int withAlpha(int color, int alpha, float opacity)
    {
      int resultAlpha = multiplyAlpha(Color.alpha(color), alpha / 255f * opacity);
      return Color.argb(resultAlpha, Color.red(color), Color.green(color), Color.blue(color));
    }

    static int compositeOver(int overlay, int base)
    {
      if (overlay == 0)
        return base;
      float oa = Color.alpha(overlay) / 255f;
      float ba = Color.alpha(base) / 255f;
      float outA = oa + ba * (1f - oa);
      if (outA <= 0f)
        return Color.TRANSPARENT;
      int r = Math.round((Color.red(overlay) * oa + Color.red(base) * ba * (1f - oa)) / outA);
      int g = Math.round((Color.green(overlay) * oa + Color.green(base) * ba * (1f - oa)) / outA);
      int b = Math.round((Color.blue(overlay) * oa + Color.blue(base) * ba * (1f - oa)) / outA);
      return Color.argb(Math.round(outA * 255f), r, g, b);
    }

    static Paint init_label_paint(Typeface font)
    {
      Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
      p.setTextAlign(Paint.Align.CENTER);
      if (font != null)
        p.setTypeface(font);
      return p;
    }
  }
}
