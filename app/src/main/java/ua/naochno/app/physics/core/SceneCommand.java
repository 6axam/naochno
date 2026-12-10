package ua.naochno.app.physics.core;
/** One atomic edit. Validation runs before the new scene becomes observable. */
public interface SceneCommand {
  Scene apply(Scene scene);
}
