package juloo.keyboard2;

import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.inputmethodservice.InputMethodService;
import android.media.AudioManager;
import android.os.Build.VERSION;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.util.DisplayMetrics;
import android.util.SparseArray;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;

public class Keyboard2View extends View
  implements View.OnTouchListener, Pointers.IPointerEventHandler
{
  private KeyboardData _keyboard;

  /** The key holding the shift key is used to set shift state from
      autocapitalisation. */
  private KeyboardData.Key _shift_key;

  /** Used to add fake pointers. */
  private KeyboardData.Key _compose_key;

  private Pointers _pointers;

  private Pointers.Modifiers _mods;

  private Config _config;

  // Resolve AudioManager only when key sounds are first used.
  private AudioManager _audioManager;
  private boolean _audioManagerResolved = false;

  private float _keyWidth;
  private float _mainLabelSize;
  private float _subLabelSize;
  private float _marginRight;
  private float _marginLeft;
  private float _marginBottom;
  private int _insets_left = 0;
  private int _insets_right = 0;
  private int _insets_bottom = 0;

  private Theme _theme;
  private Theme.Computed _tc;

  // Touch visual feedback & swipe trails (from Termux Launcher)
  private final Paint _trailPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint _fxFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint _fxStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint _fxHaloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final SparseArray<Trail> _trails = new SparseArray<Trail>();
  private final SparseArray<TouchFx> _touchFx = new SparseArray<TouchFx>();
  private final ArrayList<TouchFx> _releasedTouchFx = new ArrayList<TouchFx>();
  // Reused per-frame index; IdentityHashMap preserves the original == key matching.
  private final IdentityHashMap<KeyboardData.Key, TouchFx> _touchFxByKey =
      new IdentityHashMap<KeyboardData.Key, TouchFx>();

  private static final long PRESS_RAMP_MS = 60L;
  private static final long RELEASE_FADE_MS = 150L;

  private final RectF _tmpRect = new RectF();
  private final Rect _tmpSrcRect = new Rect();
  private final Rect _tmpDstRect = new Rect();
  private Bitmap _keyboardBitmap;
  private boolean _keyboardBitmapDirty = true;

  enum Vertical
  {
    TOP,
    CENTER,
    BOTTOM
  }

  public Keyboard2View(Context context, AttributeSet attrs)
  {
    super(context, attrs);
    _theme = new Theme(getContext(), attrs);
    _config = Config.globalConfig();
    _pointers = new Pointers(this, _config);
    initFxPaints();
    refresh_navigation_bar(context);
    setOnTouchListener(this);
    int layout_id = (attrs == null) ? 0 :
      attrs.getAttributeResourceValue(null, "layout", 0);
    if (layout_id == 0)
      reset();
    else
      setKeyboard(KeyboardData.load(getResources(), layout_id));
  }

  private void initFxPaints()
  {
    _trailPaint.setStyle(Paint.Style.STROKE);
    _trailPaint.setStrokeCap(Paint.Cap.ROUND);
    _trailPaint.setColor(_theme.pressedColor);
    if (_config != null)
      _trailPaint.setStrokeWidth(_config.swipeTrailWidthPx);
    _fxFillPaint.setStyle(Paint.Style.FILL);
    _fxFillPaint.setColor(_theme.pressedColor);
    _fxStrokePaint.setStyle(Paint.Style.STROKE);
    _fxStrokePaint.setStrokeCap(Paint.Cap.ROUND);
    _fxStrokePaint.setColor(_theme.pressedColor);
    _fxHaloPaint.setStyle(Paint.Style.STROKE);
    _fxHaloPaint.setStrokeCap(Paint.Cap.ROUND);
    _fxHaloPaint.setColor(_theme.pressedColor);
  }

  private Window getParentWindow(Context context)
  {
    if (context instanceof InputMethodService)
      return ((InputMethodService)context).getWindow().getWindow();
    if (context instanceof ContextWrapper)
      return getParentWindow(((ContextWrapper)context).getBaseContext());
    return null;
  }

  public void refresh_navigation_bar(Context context)
  {
    if (VERSION.SDK_INT < 21)
      return;
    Window w = getParentWindow(context);
    if (w == null)
      return;
    w.setNavigationBarColor(_theme.colorNavBar);
    if (VERSION.SDK_INT < 26)
      return;
    int uiFlags = getSystemUiVisibility();
    if (_theme.isLightNavBar)
      uiFlags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
    else
      uiFlags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
    setSystemUiVisibility(uiFlags);
  }

  public void setKeyboard(KeyboardData kw)
  {
    _keyboard = kw;
    _keyboardBitmapDirty = true;
    _shift_key = _keyboard.findKeyWithValue(KeyValue.SHIFT);
    _compose_key = _keyboard.findKeyWithValue(KeyValue.COMPOSE);
    KeyModifier.set_modmap(_keyboard.modmap);
    reset();
  }

  public void reset()
  {
    _mods = Pointers.Modifiers.EMPTY;
    _keyboardBitmapDirty = true;
    _pointers.clear();
    _trails.clear();
    _touchFx.clear();
    _releasedTouchFx.clear();
    _touchFxByKey.clear();
    requestLayout();
    invalidate();
  }

  void set_fake_ptr_latched(KeyboardData.Key key, KeyValue kv, boolean latched,
      boolean lock)
  {
    if (_keyboard == null || key == null)
      return;
    _pointers.set_fake_pointer_state(key, kv, latched, lock);
  }

  /** Called by auto-capitalisation. */
  public void set_shift_state(boolean latched, boolean lock)
  {
    set_fake_ptr_latched(_shift_key, KeyValue.SHIFT, latched, lock);
  }

  /** Called from [KeyEventHandler]. */
  public void set_compose_pending(boolean pending)
  {
    set_fake_ptr_latched(_compose_key, KeyValue.COMPOSE, pending, false);
  }

  /** Called from [Keyboard2.onUpdateSelection]. */
  public void set_selection_state(boolean selection_state)
  {
    if (_config.editor_config.selection_mode_enabled)
      set_fake_ptr_latched(KeyboardData.Key.EMPTY,
          KeyValue.SELECTION_MODE, selection_state, true);
  }

  public KeyValue modifyKey(KeyValue k, Pointers.Modifiers mods)
  {
    return KeyModifier.modify(k, mods);
  }

  public void onPointerDown(KeyValue k, boolean isSwipe)
  {
    updateFlags();
    _config.handler.key_down(k, isSwipe);
    invalidate();
    vibrate();
    playKeySound(k);
  }

  private void playKeySound(KeyValue k)
  {
    if (_config == null || !_config.keySoundEnabled)
      return;
    if (!_audioManagerResolved)
    {
      _audioManager = (AudioManager)getContext()
        .getSystemService(Context.AUDIO_SERVICE);
      _audioManagerResolved = true;
    }
    if (_audioManager == null)
      return;
    int effect = AudioManager.FX_KEYPRESS_STANDARD;
    if (k != null)
    {
      switch (k.getKind())
      {
        case Keyevent:
          switch (k.getKeyevent())
          {
            case KeyEvent.KEYCODE_DEL:
            case KeyEvent.KEYCODE_FORWARD_DEL:
              effect = AudioManager.FX_KEYPRESS_DELETE;
              break;
            case KeyEvent.KEYCODE_ENTER:
              effect = AudioManager.FX_KEYPRESS_RETURN;
              break;
            case KeyEvent.KEYCODE_SPACE:
              effect = AudioManager.FX_KEYPRESS_SPACEBAR;
              break;
          }
          break;
        case Char:
          if (k.getChar() == ' ')
            effect = AudioManager.FX_KEYPRESS_SPACEBAR;
          break;
        default:
          break;
      }
    }
    _audioManager.playSoundEffect(effect, -1f);
  }

  public void onPointerUp(KeyValue k, Pointers.Modifiers mods)
  {
    _config.handler.key_up(k, mods);
    updateFlags();
    invalidate();
  }

  public void onPointerHold(KeyValue k, Pointers.Modifiers mods,
      VibratorCompat.Mode vibration_mode)
  {
    _config.handler.key_up(k, mods);
    updateFlags();
    VibratorCompat.vibrate(this, _config, vibration_mode);
  }

  public void onPointerFlagsChanged(boolean shouldVibrate)
  {
    updateFlags();
    _keyboardBitmapDirty = true;
    invalidate();
    if (shouldVibrate)
      vibrate();
  }

  private void updateFlags()
  {
    _mods = _pointers.getModifiers();
    _config.handler.mods_changed(_mods);
  }

  @Override
  public boolean onTouch(View v, MotionEvent event)
  {
    int p;
    switch (event.getActionMasked())
    {
      case MotionEvent.ACTION_UP:
      case MotionEvent.ACTION_POINTER_UP:
        p = event.getActionIndex();
        int upId = event.getPointerId(p);
        finishTouchFx(upId);
        _pointers.onTouchUp(upId);
        _trails.remove(upId);
        break;
      case MotionEvent.ACTION_DOWN:
      case MotionEvent.ACTION_POINTER_DOWN:
        p = event.getActionIndex();
        int downId = event.getPointerId(p);
        float tx = event.getX(p);
        float ty = event.getY(p);
        KeyboardData.Key key = getKeyAtPosition(tx, ty);
        if (key != null)
        {
          startTouchFx(downId, key, tx, ty);
          _pointers.onTouchDown(tx, ty, downId, key);
          if (_config != null && _config.swipeTrailEnabled)
            _trails.put(downId, new Trail(tx, ty));
        }
        break;
      case MotionEvent.ACTION_MOVE:
        for (p = 0; p < event.getPointerCount(); p++)
        {
          int moveId = event.getPointerId(p);
          float mx = event.getX(p);
          float my = event.getY(p);
          _pointers.onTouchMove(mx, my, moveId);
          updateTouchFx(moveId, mx, my);
          Trail trail = _trails.get(moveId);
          if (trail != null)
            trail.update(mx, my);
        }
        break;
      case MotionEvent.ACTION_CANCEL:
        finishAllTouchFx();
        _pointers.onTouchCancel();
        _trails.clear();
        break;
      default:
        return false;
    }
    postInvalidateOnAnimation();
    return true;
  }

  private void startTouchFx(int pointerId, KeyboardData.Key key, float x, float y)
  {
    TouchFx previous = _touchFx.get(pointerId);
    if (previous != null)
      releaseTouchFx(previous, SystemClock.uptimeMillis());
    _touchFx.put(pointerId, new TouchFx(key, x, y, SystemClock.uptimeMillis()));
  }

  private void updateTouchFx(int pointerId, float x, float y)
  {
    TouchFx fx = _touchFx.get(pointerId);
    if (fx != null)
      fx.update(x, y, _config.swipe_dist_px);
  }

  private void finishTouchFx(int pointerId)
  {
    TouchFx fx = _touchFx.get(pointerId);
    if (fx == null)
      return;
    _touchFx.remove(pointerId);
    releaseTouchFx(fx, SystemClock.uptimeMillis());
  }

  private void finishAllTouchFx()
  {
    long now = SystemClock.uptimeMillis();
    for (int i = 0; i < _touchFx.size(); i++)
      releaseTouchFx(_touchFx.valueAt(i), now);
    _touchFx.clear();
  }

  private void releaseTouchFx(TouchFx fx, long now)
  {
    fx.releasedAt = now;
    _releasedTouchFx.add(fx);
  }

  private KeyboardData.Row getRowAtPosition(float ty)
  {
    float y = _config.marginTop;
    if (ty < y)
      return null;
    for (KeyboardData.Row row : _keyboard.rows)
    {
      y += (row.shift + row.height) * _tc.row_height;
      if (ty < y)
        return row;
    }
    return null;
  }

  private KeyboardData.Key getKeyAtPosition(float tx, float ty)
  {
    KeyboardData.Row row = getRowAtPosition(ty);
    float x = _marginLeft;
    if (row == null || tx < x)
      return null;
    for (KeyboardData.Key key : row.keys)
    {
      float xLeft = x + key.shift * _keyWidth;
      float xRight = xLeft + key.width * _keyWidth;
      if (tx < xLeft)
        return null;
      if (tx < xRight)
        return key;
      x = xRight;
    }
    return null;
  }

  private void vibrate()
  {
    VibratorCompat.vibrate(this, _config, VibratorCompat.Mode.TAP);
  }

  @Override
  public void onMeasure(int wSpec, int hSpec)
  {
    DisplayMetrics dm = getContext().getResources().getDisplayMetrics();
    int width = dm.widthPixels;
    _marginLeft = Math.max(_config.horizontal_margin, _insets_left);
    _marginRight = Math.max(_config.horizontal_margin, _insets_right);
    _marginBottom = _config.margin_bottom + _insets_bottom;
    _keyWidth = (width - _marginLeft - _marginRight) / _keyboard.keysWidth;
    _tc = new Theme.Computed(_theme, _config, _keyWidth, _keyboard);
    _keyboardBitmapDirty = true;
    float labelBaseSize = Math.min(
        _tc.row_height - _tc.vertical_margin,
        (width / 10 - _tc.horizontal_margin) * 3 / 2
        ) * _config.characterSize;
    _mainLabelSize = labelBaseSize * _config.labelTextSize;
    _subLabelSize = labelBaseSize * _config.sublabelTextSize;
    int height =
      (int)(_tc.row_height * _keyboard.keysHeight
          + _config.marginTop + _marginBottom);
    setMeasuredDimension(width, height);
  }

  @Override
  protected void onSizeChanged(int w, int h, int oldw, int oldh)
  {
    _keyboardBitmapDirty = true;
    super.onSizeChanged(w, h, oldw, oldh);
  }

  Rect _cached_exclusion_rect = new Rect();
  List<Rect> _cached_exclusion_rects = Arrays.asList(_cached_exclusion_rect);

  @Override
  public void onLayout(boolean changed, int left, int top, int right, int bottom)
  {
    if (!changed)
      return;
    if (VERSION.SDK_INT == 29)
    {
      _cached_exclusion_rect.set(
          left + (int)_marginLeft,
          top + (int)_config.marginTop,
          right - (int)_marginRight,
          bottom - (int)_marginBottom);
      setSystemGestureExclusionRects(_cached_exclusion_rects);
    }
  }

  @Override
  public WindowInsets onApplyWindowInsets(WindowInsets wi)
  {
    if (VERSION.SDK_INT < 35)
      return wi;
    int insets_types =
      WindowInsets.Type.systemBars()
      | WindowInsets.Type.displayCutout();
    Insets insets = wi.getInsets(insets_types);
    _insets_left = insets.left;
    _insets_right = insets.right;
    _insets_bottom = insets.bottom;
    _keyboardBitmapDirty = true;
    return WindowInsets.CONSUMED;
  }

  /** Horizontal and vertical position of the 9 indexes. */
  static final Paint.Align[] LABEL_POSITION_H = new Paint.Align[]{
    Paint.Align.CENTER, Paint.Align.LEFT, Paint.Align.RIGHT, Paint.Align.LEFT,
    Paint.Align.RIGHT, Paint.Align.LEFT, Paint.Align.RIGHT,
    Paint.Align.CENTER, Paint.Align.CENTER
  };

  static final Vertical[] LABEL_POSITION_V = new Vertical[]{
    Vertical.CENTER, Vertical.TOP, Vertical.TOP, Vertical.BOTTOM,
    Vertical.BOTTOM, Vertical.CENTER, Vertical.CENTER, Vertical.TOP,
    Vertical.BOTTOM
  };

  private static boolean isEnterKey(KeyboardData.Key k)
  {
    KeyValue v = k.keys[0];
    return v != null && v.getKind() == KeyValue.Kind.Keyevent
        && v.getKeyevent() == KeyEvent.KEYCODE_ENTER;
  }

  private Theme.Computed.Key paintFor(KeyboardData.Key k)
  {
    switch (k.role)
    {
      case Action:
        return isEnterKey(k) ? _tc.key_action : _tc.key_function;
      case Space_bar:
        return _tc.key_space_bar;
      case Suggestion:
        return _tc.key_suggestion;
      default:
        break;
    }
    KeyValue v = k.keys[0];
    if (v == null)
      return _tc.key;
    switch (v.getKind())
    {
      case Keyevent:
        switch (v.getKeyevent())
        {
          case KeyEvent.KEYCODE_ENTER:
            return _tc.key_action;
          case KeyEvent.KEYCODE_ESCAPE:
          case KeyEvent.KEYCODE_TAB:
          case KeyEvent.KEYCODE_DEL:
          case KeyEvent.KEYCODE_FORWARD_DEL:
          case KeyEvent.KEYCODE_DPAD_UP:
          case KeyEvent.KEYCODE_DPAD_DOWN:
          case KeyEvent.KEYCODE_DPAD_LEFT:
          case KeyEvent.KEYCODE_DPAD_RIGHT:
          case KeyEvent.KEYCODE_MOVE_HOME:
          case KeyEvent.KEYCODE_MOVE_END:
          case KeyEvent.KEYCODE_PAGE_UP:
          case KeyEvent.KEYCODE_PAGE_DOWN:
          case KeyEvent.KEYCODE_INSERT:
            return _tc.key_function;
          default:
            return _tc.key;
        }
      case Modifier:
      case Event:
        return _tc.key_function;
      case Editing:
        return v.getEditing() == KeyValue.Editing.SPACE_BAR
            ? _tc.key_space_bar : _tc.key_function;
      default:
        return _tc.key;
    }
  }

  @Override
  protected void onDraw(Canvas canvas)
  {
    if (_tc == null || _keyboard == null)
      return;

    ensureKeyboardBitmap();
    if (_keyboardBitmap != null)
    {
      canvas.drawBitmap(_keyboardBitmap, 0f, 0f, null);
      drawDynamicKeysAndEffects(canvas);
    }

    drawSwipeTrails(canvas);

    long now = SystemClock.uptimeMillis();
    pruneReleasedTouchFx(now);
    boolean animateNextFrame = false;
    for (int i = 0; i < _touchFx.size(); i++)
      if (_touchFx.valueAt(i).needsFrame(now))
        animateNextFrame = true;
    for (int i = 0; i < _releasedTouchFx.size(); i++)
      if (_releasedTouchFx.get(i).needsFrame(now))
        animateNextFrame = true;
    if (animateNextFrame || !_releasedTouchFx.isEmpty())
      postInvalidateOnAnimation();
  }

  // The keyboard's expensive static drawing is cached. Touch animation frames
  // then composite this bitmap and redraw only keys whose visual state changed.
  private void ensureKeyboardBitmap()
  {
    int width = getWidth();
    int height = getHeight();
    if (width <= 0 || height <= 0)
      return;
    if (_keyboardBitmap != null && !_keyboardBitmapDirty
        && _keyboardBitmap.getWidth() == width
        && _keyboardBitmap.getHeight() == height)
      return;

    if (_keyboardBitmap != null)
      _keyboardBitmap.recycle();
    _keyboardBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
    Canvas bitmapCanvas = new Canvas(_keyboardBitmap);
    drawKeyboardBase(bitmapCanvas);
    _keyboardBitmapDirty = false;
  }

  private void drawKeyboardBase(Canvas canvas)
  {
    if (_tc.keyboard_background_paint != null)
      canvas.drawRect(0, 0, getWidth(), getHeight(), _tc.keyboard_background_paint);

    float y = _tc.margin_top;
    for (KeyboardData.Row row : _keyboard.rows)
    {
      y += row.shift * _tc.row_height;
      float x = _marginLeft + _tc.margin_left;
      float keyH = row.height * _tc.row_height - _tc.vertical_margin;
      for (KeyboardData.Key k : row.keys)
      {
        x += k.shift * _keyWidth;
        float keyW = _keyWidth * k.width - _tc.horizontal_margin;
        Theme.Computed.Key keyTheme = paintFor(k);
        drawKeyContents(canvas, k, x, y, keyW, keyH, false, keyTheme);
        x += _keyWidth * k.width;
      }
      y += row.height * _tc.row_height;
    }
  }

  private void drawDynamicKeysAndEffects(Canvas canvas)
  {
    long now = SystemClock.uptimeMillis();
    indexTouchFx();
    float y = _tc.margin_top;
    for (KeyboardData.Row row : _keyboard.rows)
    {
      y += row.shift * _tc.row_height;
      float x = _marginLeft + _tc.margin_left;
      float keyH = row.height * _tc.row_height - _tc.vertical_margin;
      for (KeyboardData.Key k : row.keys)
      {
        x += k.shift * _keyWidth;
        float keyW = _keyWidth * k.width - _tc.horizontal_margin;
        boolean isKeyDown = _pointers.isKeyDown(k);
        TouchFx fx = _touchFxByKey.get(k);
        float strength = fx == null ? 0f : fx.strength(now);
        boolean scaleKey = fx != null && !fx.swiped && strength > 0f;

        if (isKeyDown || scaleKey)
        {
          int left = Math.max(0, (int)Math.floor(x));
          int top = Math.max(0, (int)Math.floor(y));
          int right = Math.min(_keyboardBitmap.getWidth(), (int)Math.ceil(x + keyW));
          int bottom = Math.min(_keyboardBitmap.getHeight(), (int)Math.ceil(y + keyH));
          if (right > left && bottom > top)
          {
            _tmpSrcRect.set(left, top, right, bottom);
            _tmpDstRect.set(left, top, right, bottom);
            canvas.drawBitmap(_keyboardBitmap, _tmpSrcRect, _tmpDstRect, null);
          }

          Theme.Computed.Key keyTheme =
              isKeyDown ? _tc.key_activated : paintFor(k);
          if (scaleKey)
          {
            canvas.save();
            float scale = 1f - 0.035f * strength;
            canvas.scale(scale, scale, x + keyW / 2f, y + keyH / 2f);
          }
          drawKeyContents(canvas, k, x, y, keyW, keyH, isKeyDown, keyTheme);
          if (scaleKey)
            canvas.restore();
        }

        if (fx != null && strength > 0f)
        {
          Theme.Computed.Key keyTheme =
              isKeyDown ? _tc.key_activated : paintFor(k);
          drawTouchFx(canvas, fx, x, y, keyW, keyH, keyTheme, strength);
        }
        x += _keyWidth * k.width;
      }
      y += row.height * _tc.row_height;
    }
  }

  private void drawKeyContents(Canvas canvas, KeyboardData.Key key,
      float x, float y, float keyW, float keyH, boolean isKeyDown,
      Theme.Computed.Key keyTheme)
  {
    drawKeyFrame(canvas, x, y, keyW, keyH, keyTheme);
    if (key.keys[0] != null)
      drawLabel(canvas, key.keys[0], keyW / 2f + x, y, keyH, isKeyDown, keyTheme);
    for (int i = 1; i < 9; i++)
      if (key.keys[i] != null)
        drawSubLabel(canvas, key.keys[i], x, y, keyW, keyH, i, isKeyDown, keyTheme);
    drawIndication(canvas, key, x, y, keyW, keyH, _tc);
  }

  private void drawSwipeTrails(Canvas canvas)
  {
    if (_config == null || !_config.swipeTrailEnabled || _trails.size() == 0)
      return;
    _trailPaint.setColor(_theme.pressedColor);
    _trailPaint.setStrokeWidth(_config.swipeTrailWidthPx);
    _fxHaloPaint.setStrokeWidth(Math.max(_config.swipeTrailWidthPx * 3.2f, 4f));
    _fxHaloPaint.setColor(withAlpha(_theme.pressedColor, 42));
    for (int i = 0; i < _trails.size(); i++)
    {
      Trail trail = _trails.valueAt(i);
      canvas.drawLine(trail.startX, trail.startY, trail.endX, trail.endY, _fxHaloPaint);
      canvas.drawLine(trail.startX, trail.startY, trail.endX, trail.endY, _trailPaint);
    }
  }

  private void pruneReleasedTouchFx(long now)
  {
    for (int i = _releasedTouchFx.size() - 1; i >= 0; i--)
      if (now - _releasedTouchFx.get(i).releasedAt >= RELEASE_FADE_MS)
        _releasedTouchFx.remove(i);
  }

  private void indexTouchFx()
  {
    _touchFxByKey.clear();
    // Active effects take precedence over released effects, as in findTouchFx().
    for (int i = _touchFx.size() - 1; i >= 0; i--)
    {
      TouchFx fx = _touchFx.valueAt(i);
      if (!_touchFxByKey.containsKey(fx.key))
        _touchFxByKey.put(fx.key, fx);
    }
    for (int i = _releasedTouchFx.size() - 1; i >= 0; i--)
    {
      TouchFx fx = _releasedTouchFx.get(i);
      if (!_touchFxByKey.containsKey(fx.key))
        _touchFxByKey.put(fx.key, fx);
    }
  }

  private void drawTouchFx(Canvas canvas, TouchFx fx, float x, float y,
      float keyW, float keyH, Theme.Computed.Key keyTheme, float strength)
  {
    float radius = keyTheme.border_radius;
    if (!fx.swiped)
    {
      float chipInset = keyTheme.border_width * 0.5f;
      _tmpRect.set(x + chipInset, y + chipInset,
          x + keyW - chipInset, y + keyH - chipInset);
      float chipRadius = Math.max(0f, radius - chipInset);
      _fxFillPaint.setColor(withAlpha(_theme.pressedColor, Math.round(28f * strength)));
      canvas.drawRoundRect(_tmpRect, chipRadius, chipRadius, _fxFillPaint);
      _fxFillPaint.setColor(withAlpha(Color.WHITE, Math.round(12f * strength)));
      canvas.drawRoundRect(_tmpRect, chipRadius, chipRadius, _fxFillPaint);
      return;
    }

    float cx = x + keyW / 2f;
    float cy = y + keyH / 2f;
    if (fx.isRotating())
    {
      float ringRadius = Math.min(keyW, keyH) * 0.31f;
      _tmpRect.set(cx - ringRadius, cy - ringRadius, cx + ringRadius, cy + ringRadius);
      float sweep = (float)Math.toDegrees(fx.angularTravel);
      sweep = Math.max(-330f, Math.min(330f, sweep));
      _fxHaloPaint.setStrokeWidth(Math.max(5f, ringRadius * 0.24f));
      _fxHaloPaint.setColor(withAlpha(_theme.pressedColor, Math.round(38f * strength)));
      canvas.drawArc(_tmpRect, (float)Math.toDegrees(fx.firstAngle), sweep, false, _fxHaloPaint);
      _fxStrokePaint.setStrokeWidth(Math.max(1.8f, ringRadius * 0.075f));
      _fxStrokePaint.setColor(withAlpha(_theme.pressedColor, Math.round(205f * strength)));
      canvas.drawArc(_tmpRect, (float)Math.toDegrees(fx.firstAngle), sweep, false, _fxStrokePaint);
      return;
    }

    float dx = fx.x - fx.downX;
    float dy = fx.y - fx.downY;
    float scale = Math.max(Math.abs(dx) / Math.max(1f, keyW * 0.40f),
        Math.abs(dy) / Math.max(1f, keyH * 0.38f));
    if (scale < 1f) scale = 1f;
    float ex = cx + dx / scale;
    float ey = cy + dy / scale;
    _fxHaloPaint.setStrokeWidth(Math.max(5f, Math.min(keyW, keyH) * 0.17f));
    _fxHaloPaint.setColor(withAlpha(_theme.pressedColor, Math.round(44f * strength)));
    canvas.drawLine(cx, cy, ex, ey, _fxHaloPaint);
    _fxStrokePaint.setStrokeWidth(Math.max(1.8f, Math.min(keyW, keyH) * 0.045f));
    _fxStrokePaint.setColor(withAlpha(_theme.pressedColor, Math.round(220f * strength)));
    canvas.drawLine(cx, cy, ex, ey, _fxStrokePaint);
    _fxFillPaint.setColor(withAlpha(_theme.pressedColor, Math.round(190f * strength)));
    canvas.drawCircle(ex, ey, Math.max(2.2f, Math.min(keyW, keyH) * 0.055f), _fxFillPaint);
  }

  private static int withAlpha(int color, int alpha)
  {
    return Color.argb(Math.max(0, Math.min(255, alpha)),
        Color.red(color), Color.green(color), Color.blue(color));
  }

  @Override
  public void onDetachedFromWindow()
  {
    _trails.clear();
    _touchFx.clear();
    _releasedTouchFx.clear();
    if (_keyboardBitmap != null)
    {
      _keyboardBitmap.recycle();
      _keyboardBitmap = null;
    }
    _keyboardBitmapDirty = true;
    super.onDetachedFromWindow();
  }

  /** Draw borders and background of the key. */
  void drawKeyFrame(Canvas canvas, float x, float y, float keyW, float keyH,
      Theme.Computed.Key tc)
  {
    float r = tc.border_radius;
    float w = tc.border_width;
    float padding = w / 2.f;
    _tmpRect.set(x + padding, y + padding, x + keyW - padding, y + keyH - padding);
    tc.positionGradient(y, keyH);
    canvas.drawRoundRect(_tmpRect, r, r, tc.bg_paint);
    if (w > 0.f)
    {
      if (tc.border_uniform)
      {
        canvas.drawRoundRect(_tmpRect, r, r, tc.border_left_paint);
        return;
      }
      float overlap = r - r * 0.85f + w; // sin(45°)
      drawBorder(canvas, x, y, x + overlap, y + keyH, tc.border_left_paint, tc);
      drawBorder(canvas, x + keyW - overlap, y, x + keyW, y + keyH, tc.border_right_paint, tc);
      drawBorder(canvas, x, y, x + keyW, y + overlap, tc.border_top_paint, tc);
      drawBorder(canvas, x, y + keyH - overlap, x + keyW, y + keyH, tc.border_bottom_paint, tc);
    }
  }

  void drawBorder(Canvas canvas, float clipl, float clipt, float clipr,
      float clipb, Paint paint, Theme.Computed.Key tc)
  {
    float r = tc.border_radius;
    canvas.save();
    canvas.clipRect(clipl, clipt, clipr, clipb);
    canvas.drawRoundRect(_tmpRect, r, r, paint);
    canvas.restore();
  }

  private int labelColor(KeyValue k, boolean isKeyDown, boolean sublabel,
      Theme.Computed.Key tc)
  {
    if (isKeyDown)
    {
      int flags = _pointers.getKeyFlags(k);
      if (flags != -1)
      {
        if ((flags & Pointers.FLAG_P_LOCKED) != 0)
          return _theme.lockedColor;
        return _theme.activatedColor;
      }
      return _theme.pressedColor;
    }
    if (k.hasFlagsAny(KeyValue.FLAG_SECONDARY | KeyValue.FLAG_GREYED))
    {
      if (k.hasFlagsAny(KeyValue.FLAG_GREYED))
        return tc.greyedLabelColor;
      return tc.secondaryLabelColor;
    }
    return sublabel ? tc.subLabelColor : tc.labelColor;
  }

  private KeyValue shiftedKeyeventLabel(KeyValue kv)
  {
    if (kv.getKind() != KeyValue.Kind.Keyevent
        || _mods == null || !_mods.has(KeyValue.Modifier.SHIFT))
      return kv;
    String symbol = kv.getString();
    if (symbol.length() != 1)
      return kv;
    char c = symbol.charAt(0);
    char upper = Character.toUpperCase(c);
    return (upper == c) ? kv : kv.withSymbol(String.valueOf(upper));
  }

  private void drawLabel(Canvas canvas, KeyValue kv, float x, float y,
      float keyH, boolean isKeyDown, Theme.Computed.Key tc)
  {
    kv = modifyKey(kv, _mods);
    if (kv == null)
      return;
    kv = shiftedKeyeventLabel(kv);
    float textSize = scaleTextSize(kv, true);
    String label = kv.getString();
    Paint p = tc.label_paint(kv.hasFlagsAny(KeyValue.FLAG_KEY_FONT), label,
        labelColor(kv, isKeyDown, false, tc), textSize);
    canvas.drawText(label, x, (keyH - p.ascent() - p.descent()) / 2f + y, p);
  }

  private void drawSubLabel(Canvas canvas, KeyValue kv, float x, float y,
      float keyW, float keyH, int sub_index, boolean isKeyDown,
      Theme.Computed.Key tc)
  {
    Paint.Align a = LABEL_POSITION_H[sub_index];
    Vertical v = LABEL_POSITION_V[sub_index];
    kv = modifyKey(kv, _mods);
    if (kv == null)
      return;
    kv = shiftedKeyeventLabel(kv);
    float textSize = scaleTextSize(kv, false);
    String label = kv.getString();
    Paint p = tc.sublabel_paint(kv.hasFlagsAny(KeyValue.FLAG_KEY_FONT), label,
        labelColor(kv, isKeyDown, true, tc), textSize, a);
    float subPadding = _config.keyPadding;
    if (a != Paint.Align.CENTER && v != Vertical.CENTER)
      subPadding += tc.border_radius * 0.3f;
    if (v == Vertical.CENTER)
      y += (keyH - p.ascent() - p.descent()) / 2f;
    else
      y += (v == Vertical.TOP) ? subPadding - p.ascent() : keyH - subPadding - p.descent();
    if (a == Paint.Align.CENTER)
      x += keyW / 2f;
    else
      x += (a == Paint.Align.LEFT) ? subPadding : keyW - subPadding;
    int label_len = label.length();
    if (label_len > 3 && kv.getKind() == KeyValue.Kind.String)
      label_len = 3;
    canvas.drawText(label, 0, label_len, x, y, p);
  }

  private void drawIndication(Canvas canvas, KeyboardData.Key k, float x,
      float y, float keyW, float keyH, Theme.Computed tc)
  {
    if (k.indication == null || k.indication.equals(""))
      return;
    Paint p = tc.indication_paint;
    p.setTextSize(_subLabelSize);
    canvas.drawText(k.indication, 0, k.indication.length(),
        x + keyW / 2f, (keyH - p.ascent() - p.descent()) * 4 / 5 + y, p);
  }

  private float scaleTextSize(KeyValue k, boolean main_label)
  {
    float smaller_font = k.hasFlagsAny(KeyValue.FLAG_SMALLER_FONT) ? 0.75f : 1.f;
    float label_size = main_label ? _mainLabelSize : _subLabelSize;
    return label_size * smaller_font;
  }

  private static final class Trail
  {
    final float startX;
    final float startY;
    float endX;
    float endY;

    Trail(float x, float y)
    {
      startX = endX = x;
      startY = endY = y;
    }

    void update(float x, float y)
    {
      endX = x;
      endY = y;
    }
  }

  private static final class TouchFx
  {
    final KeyboardData.Key key;
    final float downX;
    final float downY;
    final long downAt;
    float x;
    float y;
    boolean swiped;
    double firstAngle = Double.NaN;
    double lastAngle = Double.NaN;
    double angularTravel;
    long releasedAt = -1L;

    TouchFx(KeyboardData.Key key, float x, float y, long downAt)
    {
      this.key = key;
      downX = x;
      downY = y;
      this.x = x;
      this.y = y;
      this.downAt = downAt;
    }

    void update(float x, float y, float swipeDistance)
    {
      this.x = x;
      this.y = y;
      float dx = x - downX;
      float dy = y - downY;
      float distance = (float)Math.hypot(dx, dy);
      if (distance < swipeDistance * 0.72f)
        return;
      swiped = true;
      double angle = Math.atan2(dy, dx);
      if (Double.isNaN(firstAngle))
        firstAngle = angle;
      if (!Double.isNaN(lastAngle))
      {
        double delta = angle - lastAngle;
        while (delta > Math.PI) delta -= Math.PI * 2.0;
        while (delta < -Math.PI) delta += Math.PI * 2.0;
        if (Math.abs(delta) < 1.25)
          angularTravel += delta;
      }
      lastAngle = angle;
    }

    boolean isRotating()
    {
      return Math.abs(angularTravel) > 1.05;
    }

    float strength(long now)
    {
      float ramp = Math.min(1f, Math.max(0f, (now - downAt) / (float)PRESS_RAMP_MS));
      if (releasedAt < 0L)
        return ramp;
      float fade = 1f - Math.min(1f,
          Math.max(0f, (now - releasedAt) / (float)RELEASE_FADE_MS));
      return ramp * fade;
    }

    boolean needsFrame(long now)
    {
      return (releasedAt < 0L && now - downAt < PRESS_RAMP_MS)
          || (releasedAt >= 0L && now - releasedAt < RELEASE_FADE_MS);
    }
  }
}
