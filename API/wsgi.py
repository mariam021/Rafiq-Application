from main import app

def handler(event, context):
    from mangum import Mangum
    return Mangum(app)(event, context)