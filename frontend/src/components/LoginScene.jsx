import "./LoginScene.css";

/**
 * Decorative illustration for the sign-in page: a floating farm island with crops,
 * irrigation channels, a pond, a glass tank and solar panels (CSS 3D).
 * It shows no data and no text, so it is hidden from assistive technologies.
 */
function LoginScene() {
  return (
    <div className="login-scene" aria-hidden="true">
      <span className="login-scene-sun" />
      <span className="login-scene-shadow" />
      <div className="login-scene-stage">
        <div className="login-scene-float">
          <div className="login-scene-world">
            <span className="ls-side ls-side--front" />
            <span className="ls-side ls-side--left" />
            <span className="ls-top">
              <span className="ls-plot ls-plot--a" />
              <span className="ls-plot ls-plot--b" />
              <span className="ls-plot ls-plot--c" />
              <span className="ls-plot ls-plot--d" />
              <span className="ls-pond" />
              <span className="ls-panels">
                <span />
                <span />
                <span />
              </span>
              <span className="ls-channel ls-channel--h" />
              <span className="ls-channel ls-channel--v" />
            </span>
            <span className="ls-tank">
              <span className="ls-tank-water" />
            </span>
            <span className="ls-palm ls-palm--a" />
            <span className="ls-palm ls-palm--b" />
          </div>
        </div>
      </div>
    </div>
  );
}

export default LoginScene;
