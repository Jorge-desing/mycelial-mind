extends Node

# Material Maker 1.7/1.8 Windows CLI export workaround (upstream issue #1506).
# mm_renderer initializes its RenderingDevice on a worker thread while --export-material
# starts during the same startup pass. Waiting here avoids STATUS_ACCESS_VIOLATION.

const TIMEOUT_MS: int = 30000

func _ready() -> void:
	var renderer: Node = get_node_or_null("/root/mm_renderer")
	if renderer == null:
		return
	var started_at: int = Time.get_ticks_msec()
	while Time.get_ticks_msec() - started_at < TIMEOUT_MS:
		var mutex: Mutex = renderer.get("rendering_mutex")
		if mutex != null and mutex.try_lock():
			var thread_running: bool = renderer.get("rendering_thread_running")
			var device = renderer.get("rendering_device")
			mutex.unlock()
			if device != null and not thread_running:
				return
		OS.delay_msec(5)

func _exit_tree() -> void:
	var renderer: Node = get_node_or_null("/root/mm_renderer")
	if renderer == null:
		return
	var handler = renderer.get("shader_error_handler")
	if is_instance_valid(handler):
		handler.free()
		renderer.set("shader_error_handler", null)
